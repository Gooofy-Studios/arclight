package studio.gooofy.arclight.sources.plex

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.Url
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.AuthRequest
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemPage
import studio.gooofy.arclight.core.model.ItemQuery
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.LibraryId
import studio.gooofy.arclight.core.model.LibraryType
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.model.PersonProfile
import studio.gooofy.arclight.core.model.PlaybackEvent
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.RecentTitles
import studio.gooofy.arclight.core.model.ServerProbe
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SoundFeature
import studio.gooofy.arclight.core.model.SourceConnector
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.model.TranscodeRequest
import studio.gooofy.arclight.core.model.TrickplayImages
import studio.gooofy.arclight.core.model.isRelayAddress
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.model.WatchState
import studio.gooofy.arclight.core.network.LocalProbes
import studio.gooofy.arclight.core.network.PROBE_TIMEOUT
import studio.gooofy.arclight.core.network.probeWithin
import studio.gooofy.arclight.core.network.safeCall
import kotlin.time.Instant

class PlexConnector(private val http: HttpClient, client: ClientInfo, private val account: PlexAccount) : SourceConnector {
    private val plex = PlexClient(http, client)
    private val streams = PlexStreams(plex)
    private val localProbes = LocalProbes()
    private val recentTitles = RecentTitles()

    override val kind = SourceKind.Plex

    override suspend fun authenticate(request: AuthRequest): SourceSession {
        val token = request.accountToken ?: throw AppException(AppError.Unauthorized)
        val server = account.server(token, request.deviceId, request.serverId)
        val user = account.user(token, request.deviceId)
        val baseUrl = firstAnswering(server) ?: throw AppException(AppError.Unreachable)
        return SourceSession(
            sourceId = SourceId("plex:${server.clientIdentifier}:${user.uuid}"),
            kind = kind,
            name = server.name,
            baseUrl = baseUrl,
            userId = user.uuid,
            accessToken = server.accessToken ?: token,
            deviceId = request.deviceId,
            username = user.title.ifBlank { user.username.orEmpty() },
            serverId = server.clientIdentifier,
            addresses = (listOf(baseUrl) + server.localAddresses + server.remoteAddresses).distinct(),
            accountToken = token,
        )
    }

    private suspend fun firstAnswering(server: ResourceDto): String? =
        listOf(server.localAddresses, server.remoteAddresses, server.relayAddresses).firstNotNullOfOrNull { addresses ->
            coroutineScope { addresses.map { async { it.takeIf { _ -> probe(it)?.serverId == server.clientIdentifier } } }.awaitAll() }
                .firstNotNullOfOrNull { it }
        }

    override suspend fun signIn(session: SourceSession, username: String, password: String, deviceId: String): SourceSession {
        val token = session.accountToken ?: throw AppException(AppError.Unauthorized)
        val user = account.homeUsers(token, session.deviceId).firstOrNull { it.title == username } ?: throw AppException(AppError.Unauthorized)
        val userToken = account.switchUser(token, deviceId, user, password)
        return authenticate(AuthRequest(session.baseUrl, username, password, deviceId, userToken, session.serverId))
    }

    override suspend fun publicUsers(baseUrl: String): List<ServerUser> = emptyList()

    override suspend fun users(session: SourceSession): List<ServerUser> {
        val token = session.accountToken ?: return emptyList()
        return account.homeUsers(token, session.deviceId).map { ServerUser(it.uuid, it.title, it.protected, usesPin = true) }
    }

    override suspend fun currentAddresses(session: SourceSession): List<String> {
        val token = session.accountToken ?: return emptyList()
        return account.server(token, session.deviceId, session.serverId).run { localAddresses + remoteAddresses + relayAddresses }
    }

    override suspend fun probe(baseUrl: String): ServerProbe? =
        probeWithin(if (isRelayAddress(baseUrl)) RELAY_TIMEOUT else PROBE_TIMEOUT) { http.identify(baseUrl) }

    override suspend fun probeOnLocalNetwork(baseUrl: String, certificateHost: String): ServerProbe? =
        localProbes.probe(certificateHost) { it.identify(baseUrl) }

    private suspend fun HttpClient.identify(baseUrl: String): ServerProbe? =
        get("${baseUrl.trimEnd('/')}/identity") { header(HttpHeaders.Accept, ContentType.Application.Json) }
            .body<ContainerResponseDto>().container.machineIdentifier?.let { ServerProbe(it, emptyList()) }

    override suspend fun libraries(session: SourceSession): List<Library> = safeCall {
        val sections = sections(session).map { (section, directory) ->
            val type = if (section.holdsShows) LibraryType.Shows else LibraryType.Movies
            Library(section.libraryId, session.sourceId, directory.title.orEmpty(), type, session.poster(directory.composite))
        }
        sections + listOfNotNull(
            group(session, COLLECTIONS_LIBRARY, "Collections", LibraryType.Collections),
            group(session, PLAYLISTS_LIBRARY, "Playlists", LibraryType.Playlists),
        )
    }

    private suspend fun sections(session: SourceSession): List<Pair<Section, DirectoryDto>> =
        plex.container(session, "/library/sections").directories
            .filter { it.type == Section.MOVIE || it.type == Section.SHOW }
            .map { Section(it.key.orEmpty(), holdsShows = it.type == Section.SHOW) to it }

    private suspend fun group(session: SourceSession, id: String, name: String, type: LibraryType): Library? {
        val count = items(session, ItemQuery(ItemId(id), limit = 1)).totalCount
        return if (count == 0) null else Library(LibraryId(id), session.sourceId, name, type, imageUrl = null)
    }

    override suspend fun items(session: SourceSession, query: ItemQuery): ItemPage {
        if (query.filters.isFavorite) return ItemPage(emptyList(), 0)
        return safeCall {
            val layouts = if (SoundFeature.Surround in query.filters.sounds) surroundLayouts(session, query.parentId) else emptyList()
            if (SoundFeature.Surround in query.filters.sounds && layouts.isEmpty()) return@safeCall ItemPage(emptyList(), 0)
            val result = plex.container(session, query.path) {
                if (query.ids.isEmpty()) page(query.startIndex, query.limit)
                if (query.listsByType) listing(session, query, layouts)
                parameter("includeGuids", 1)
            }
            ItemPage(result.metadata.map { it.toMediaItem(session) }.withinRating(session), result.totalSize ?: result.size)
        }
    }

    private val ItemQuery.path: String
        get() {
            if (ids.isNotEmpty()) return "/library/metadata/${ids.joinToString(",") { it.value }}"
            Section.of(parentId)?.let { return "/library/sections/${it.key}/all" }
            return when (val parent = parentId?.value) {
                null, COLLECTIONS_LIBRARY -> if (itemTypes == setOf(MediaItemType.Playlist)) PLAYLISTS else "/library/all"
                PLAYLISTS_LIBRARY -> PLAYLISTS
                else -> "/library/metadata/$parent/children"
            }
        }

    private val ItemQuery.listsByType: Boolean get() = ids.isEmpty() && path.endsWith("/all")

    private fun HttpRequestBuilder.listing(session: SourceSession, query: ItemQuery, surroundLayouts: List<String>) {
        val listed = if (query.parentId?.value == COLLECTIONS_LIBRARY) setOf(MediaItemType.Collection) else query.itemTypes
        types(listed)
        query.sort?.let { sort(it) }
        filters(query.filters, listed, surroundLayouts)
        if (listed != setOf(MediaItemType.Collection)) maxRating(session)
    }

    private fun HttpRequestBuilder.maxRating(session: SourceSession) {
        parameter("contentRating", session.maxRating?.allowedRatings?.joinToString(","))
    }

    private suspend fun surroundLayouts(session: SourceSession, parentId: ItemId?): List<String> {
        val section = Section.of(parentId) ?: return emptyList()
        return plex.container(session, "/library/sections/${section.key}/audioLayout").directories
            .mapNotNull { it.title }
            .filter { layout -> SURROUND_LAYOUTS.any(layout::startsWith) }
    }

    override suspend fun genres(session: SourceSession, parentId: ItemId, itemTypes: Set<MediaItemType>): List<String> = safeCall {
        val section = Section.of(parentId) ?: return@safeCall emptyList()
        plex.container(session, "/library/sections/${section.key}/genre").directories.mapNotNull { it.title }
    }

    override suspend fun item(session: SourceSession, id: ItemId): MediaItem = safeCall {
        plex.container(session, "/library/metadata/${id.value}") {
            listOf("includeGuids", "includeMarkers", "includeChapters").forEach { parameter(it, 1) }
        }.metadata.firstOrNull()?.toMediaItem(session) ?: throw AppException(AppError.Server(NOT_FOUND))
    }

    override suspend fun itemsWithProviderIds(session: SourceSession, type: MediaItemType, providerIds: Map<String, String>): List<MediaItem> {
        if (providerIds.isEmpty()) return emptyList()
        return recentTitles.of(session) { titles(session) }
            .filter { item -> item.type == type && providerIds.any { (name, id) -> item.providerIds[name].equals(id, ignoreCase = true) } }
    }

    override suspend fun extras(session: SourceSession, id: ItemId): List<MediaItem> = list(session, "/library/metadata/${id.value}/extras")

    override suspend fun collectionsContaining(session: SourceSession, id: ItemId): List<MediaItem> = safeCall {
        val tags = plex.container(session, "/library/metadata/${id.value}") { parameter("includeCollections", 1) }
            .metadata.firstOrNull()?.collections.orEmpty().mapNotNull { it.id }
        if (tags.isEmpty()) return@safeCall emptyList()
        plex.container(session, "/library/all") { types(setOf(MediaItemType.Collection)) }
            .metadata.filter { it.index?.toLong() in tags }.map { it.toMediaItem(session) }
    }

    override suspend fun playlistItems(session: SourceSession, playlistId: ItemId): List<MediaItem> =
        list(session, "/playlists/${playlistId.value}/items")

    override suspend fun similar(session: SourceSession, id: ItemId, limit: Int): List<MediaItem> =
        list(session, "/library/metadata/${id.value}/similar") { page(0, limit) }

    override suspend fun person(session: SourceSession, id: ItemId): PersonProfile = safeCall {
        val person = plex.container(session, "/library/people/${id.value}").directories.firstOrNull() ?: throw AppException(AppError.Server(NOT_FOUND))
        PersonProfile(id, person.tag.orEmpty(), overview = null, session.image(person.thumb, width = 600, height = 600), born = null, died = null, birthPlace = null)
    }

    override suspend fun personItems(session: SourceSession, id: ItemId): List<MediaItem> =
        list(session, "/library/people/${id.value}/media")
            .filter { it.type == MediaItemType.Movie || it.type == MediaItemType.Series }
            .sortedByDescending { it.year }

    override suspend fun episodes(session: SourceSession, seriesId: ItemId, seasonId: ItemId?): List<MediaItem> =
        list(session, "/library/metadata/${(seasonId ?: seriesId).value}/${if (seasonId == null) "allLeaves" else "children"}")

    override suspend fun continueWatching(session: SourceSession, limit: Int): List<MediaItem> =
        list(session, "/hubs/continueWatching/items").filter { it.userData.positionSeconds > 0 }.take(limit)

    override suspend fun nextUp(session: SourceSession, limit: Int, seriesId: ItemId?): List<MediaItem> {
        if (seriesId != null) return listOfNotNull(nextInSeries(session, seriesId)).withinRating(session)
        return list(session, "/library/onDeck").filter { it.type == MediaItemType.Episode && it.userData.positionSeconds == 0.0 }.take(limit)
    }

    private suspend fun nextInSeries(session: SourceSession, seriesId: ItemId): MediaItem? = safeCall {
        plex.container(session, "/library/metadata/${seriesId.value}") { parameter("includeOnDeck", 1) }
            .metadata.firstOrNull()?.onDeck?.episode?.toMediaItem(session)
    }

    override suspend fun nextEpisode(session: SourceSession, episode: MediaItem): MediaItem? =
        siblings(session, episode).dropWhile { it.id != episode.id }.drop(1).firstOrNull()

    override suspend fun previousEpisode(session: SourceSession, episode: MediaItem): MediaItem? =
        siblings(session, episode).takeWhile { it.id != episode.id }.lastOrNull()

    private suspend fun siblings(session: SourceSession, episode: MediaItem): List<MediaItem> {
        val seriesId = episode.details.seriesId ?: return emptyList()
        return episodes(session, seriesId, seasonId = null).filter { (it.seasonNumber == 0) == (episode.seasonNumber == 0) }
    }

    override suspend fun recentlyAdded(session: SourceSession, limit: Int, parentId: ItemId?): List<MediaItem> {
        val section = Section.of(parentId) ?: return recentlyAddedEverywhere(session, limit)
        return list(session, "/library/sections/${section.key}/all") {
            parameter("sort", if (section.holdsShows) "episode.addedAt:desc" else "addedAt:desc")
            maxRating(session)
            page(0, limit)
        }
    }

    private suspend fun recentlyAddedEverywhere(session: SourceSession, limit: Int): List<MediaItem> = safeCall {
        val titles = plex.container(session, "/library/recentlyAdded") { page(0, RECENT_WINDOW) }.metadata
            .mapNotNull { it.titleKey }
            .distinct()
        if (titles.isEmpty()) return@safeCall emptyList()
        val items = items(session, ItemQuery(parentId = null, ids = titles.map(::ItemId))).items.associateBy { it.id.value }
        titles.mapNotNull(items::get).take(limit)
    }

    private val MetadataDto.titleKey: String?
        get() = when (type) {
            "movie", "show" -> ratingKey
            "season" -> parentRatingKey
            "episode" -> grandparentRatingKey
            else -> null
        }

    override suspend fun unwatchedPicks(session: SourceSession, limit: Int): List<MediaItem> = coroutineScope {
        TITLE_TYPES.map { type -> async { unwatchedPicks(session, limit, type) } }.awaitAll().flatten().shuffled().take(limit)
    }

    private suspend fun unwatchedPicks(session: SourceSession, limit: Int, type: MediaItemType): List<MediaItem> = list(session, "/library/all") {
        types(setOf(type))
        watchState(WatchState.Unwatched, isShows = type == MediaItemType.Series)
        parameter("sort", "random")
        maxRating(session)
        page(0, limit)
    }

    override suspend fun search(session: SourceSession, term: String, limit: Int): List<MediaItem> = safeCall {
        find(session, term, "movies,tv", limit).mapNotNull { it.metadata?.toMediaItem(session) }
            .filter { it.type in SEARCHED_TYPES }
            .withinRating(session)
    }

    override suspend fun people(session: SourceSession, term: String, limit: Int): List<Person> = safeCall {
        find(session, term, "people", limit).mapNotNull { it.directory?.toPerson(session) }.distinctBy { it.id }
    }

    private suspend fun find(session: SourceSession, term: String, types: String, limit: Int): List<SearchResultDto> =
        plex.container(session, "/library/search") {
            parameter("query", term)
            parameter("searchTypes", types)
            parameter("limit", limit)
        }.searchResults

    override suspend fun titles(session: SourceSession): List<MediaItem> = list(session, "/library/all") {
        types(TITLE_TYPES)
        maxRating(session)
        parameter("excludeElements", "Media,Role,Director,Writer,Producer,Country,Image")
        parameter("excludeFields", "summary,tagline")
    }

    override suspend fun streamEndpoint(session: SourceSession, item: MediaItem, version: MediaVersion): StreamEndpoint = safeCall {
        streams.original(session, streams.file(session, item.id, version.id))
    }

    override suspend fun transcodeEndpoint(session: SourceSession, item: MediaItem, version: MediaVersion, request: TranscodeRequest) = safeCall {
        streams.converted(session, streams.file(session, item.id, version.id), request)
    }

    override suspend fun stopTranscode(session: SourceSession, playSessionId: String) = safeCall { streams.stop(session, playSessionId) }

    override suspend fun subtitleEndpoint(session: SourceSession, item: MediaItem, version: MediaVersion, stream: MediaStream) =
        StreamEndpoint("${session.baseUrl}/${item.id.value}/${version.id.value}/${stream.index}", emptyMap())

    override suspend fun subtitles(session: SourceSession, endpoint: StreamEndpoint): String = safeCall {
        val (item, version, index) = Url(endpoint.url).rawSegments.takeLast(3)
        val file = streams.file(session, ItemId(item), VersionId(version))
        val stream = file.stream(index.toInt()) ?: throw AppException(AppError.Server(NOT_FOUND))
        if (stream.isExternal) plex.send(session, HttpMethod.Get, stream.key!!).bodyAsText() else streams.embeddedSubtitles(session, file, stream)
    }

    override suspend fun trickplayImages(session: SourceSession, item: MediaItem, version: MediaVersion): TrickplayImages? = try {
        safeCall {
            val file = streams.file(session, item.id, version.id)
            TrickplayImages.Bif(plex.send(session, HttpMethod.Get, "/library/parts/${file.part.id}/indexes/sd").body())
        }
    } catch (e: AppException) {
        if (e.error is AppError.Server) null else throw e
    }

    override suspend fun reportPlayback(session: SourceSession, report: PlaybackReport) {
        safeCall {
            plex.send(session, HttpMethod.Get, "/:/timeline") {
                parameter("ratingKey", report.itemId.value)
                parameter("key", "/library/metadata/${report.itemId.value}")
                parameter("state", report.state)
                parameter("time", (report.positionSeconds * MILLIS).toLong())
                parameter("duration", report.durationSeconds?.let { (it * MILLIS).toLong() })
                header(SESSION_PARAMETER, report.sessionId)
            }
        }
    }

    private val PlaybackReport.state: String
        get() = when {
            event == PlaybackEvent.Stopped -> "stopped"
            isPaused -> "paused"
            else -> "playing"
        }

    override suspend fun setPlayed(session: SourceSession, id: ItemId, played: Boolean, playedAt: Instant?) {
        safeCall {
            plex.send(session, HttpMethod.Get, if (played) "/:/scrobble" else "/:/unscrobble") {
                parameter("key", id.value)
                parameter("identifier", LIBRARY_IDENTIFIER)
            }
        }
    }

    override suspend fun setFavorite(session: SourceSession, id: ItemId, favorite: Boolean) = Unit

    override suspend fun addToCollection(session: SourceSession, collectionId: ItemId, id: ItemId) {
        safeCall { plex.send(session, HttpMethod.Put, "/library/collections/${collectionId.value}/items") { parameter("uri", session.itemUri(id)) } }
    }

    override suspend fun createCollection(session: SourceSession, name: String, id: ItemId?) {
        safeCall {
            val item = id?.let { plex.container(session, "/library/metadata/${it.value}").metadata.firstOrNull() }
            val sectionId = item?.librarySectionID?.toString() ?: firstMovieSection(session)
            plex.send(session, HttpMethod.Post, "/library/collections") {
                parameter("title", name)
                parameter("smart", 0)
                parameter("type", item?.itemType?.plexType ?: MediaItemType.Movie.plexType)
                parameter("sectionId", sectionId)
                parameter("uri", id?.let { session.itemUri(it) })
            }
        }
    }

    private suspend fun firstMovieSection(session: SourceSession): String? =
        sections(session).map { it.first }.let { all -> all.firstOrNull { !it.holdsShows } ?: all.firstOrNull() }?.key

    private suspend fun list(session: SourceSession, path: String, configure: HttpRequestBuilder.() -> Unit = {}): List<MediaItem> = safeCall {
        plex.container(session, path) {
            parameter("includeGuids", 1)
            configure()
        }.metadata.map { it.toMediaItem(session) }.withinRating(session)
    }

    private companion object {
        const val PLAYLISTS = "/playlists?playlistType=video"
        const val LIBRARY_IDENTIFIER = "com.plexapp.plugins.library"
        const val RECENT_WINDOW = 50
        const val NOT_FOUND = 404
        const val RELAY_TIMEOUT = 8_000L
        const val MILLIS = 1000
        val SURROUND_LAYOUTS = listOf("5.1", "6.1", "7.1")
        val TITLE_TYPES = setOf(MediaItemType.Movie, MediaItemType.Series)
        val SEARCHED_TYPES = TITLE_TYPES + MediaItemType.Episode

        fun SourceSession.itemUri(id: ItemId) = "server://$serverId/$LIBRARY_IDENTIFIER/library/metadata/${id.value}"
    }
}
