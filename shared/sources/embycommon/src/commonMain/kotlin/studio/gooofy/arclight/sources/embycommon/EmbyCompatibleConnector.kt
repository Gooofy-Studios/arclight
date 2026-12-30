package studio.gooofy.arclight.sources.embycommon

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.prepareGet
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.URLBuilder
import io.ktor.http.contentType
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.io.readByteArray
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.ArtworkOption
import studio.gooofy.arclight.core.model.AuthRequest
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.ItemPage
import studio.gooofy.arclight.core.model.ItemQuery
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.PlaybackEvent
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.model.PersonProfile
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.core.model.ServerProbe
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceConnector
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.model.SubtitleFormat
import studio.gooofy.arclight.core.model.Suggestion
import studio.gooofy.arclight.core.model.Conversion
import studio.gooofy.arclight.core.model.TranscodeRequest
import studio.gooofy.arclight.core.model.TrickplayImages
import studio.gooofy.arclight.core.model.VideoRange
import studio.gooofy.arclight.core.model.WatchState
import studio.gooofy.arclight.core.model.SoundFeature
import studio.gooofy.arclight.core.network.LocalProbes
import studio.gooofy.arclight.core.network.probeWithin
import studio.gooofy.arclight.core.network.safeCall
import kotlin.time.Instant

abstract class EmbyCompatibleConnector(
    private val http: HttpClient,
    private val client: ClientInfo,
) : SourceConnector {
    protected abstract val authorizationHeader: String
    protected abstract val tokenParameter: String
    protected abstract val routes: ServerRoutes
    private val localProbes = LocalProbes()

    protected abstract fun recognizes(productName: String?): Boolean
    protected abstract fun streamHeaders(session: SourceSession): Map<String, String>
    protected abstract fun playedDate(playedAt: Instant): String

    override suspend fun authenticate(request: AuthRequest): SourceSession = safeCall {
        val baseUrl = normalizeBaseUrl(request.baseUrl)
        val result: AuthenticationResultDto = http.post("$baseUrl/Users/AuthenticateByName") {
            authorize(request.deviceId, token = null)
            contentType(ContentType.Application.Json)
            setBody(AuthenticateByNameRequest(request.username, request.password))
        }.body()
        val info = http.get("$baseUrl/System/Info/Public").body<SystemInfoDto>()
        SourceSession(
            sourceId = SourceId("${kind.name.lowercase()}:$baseUrl:${result.user.id}"),
            kind = kind,
            name = info.serverName ?: baseUrl,
            baseUrl = baseUrl,
            userId = result.user.id,
            accessToken = result.accessToken,
            deviceId = request.deviceId,
            serverId = info.id,
            addresses = (listOf(baseUrl) + info.addresses).distinct(),
        )
    }

    override suspend fun probe(baseUrl: String, timeoutMillis: Long): ServerProbe? = probeWithin(timeoutMillis) { http.identify(baseUrl) }

    private suspend fun HttpClient.identify(baseUrl: String): ServerProbe? =
        get("${normalizeBaseUrl(baseUrl)}/System/Info/Public").body<SystemInfoDto>().toProbe()

    private fun SystemInfoDto.toProbe(): ServerProbe? = id?.takeIf { recognizes(productName) }?.let { ServerProbe(it, addresses, serverName) }

    override suspend fun publicUsers(baseUrl: String): List<ServerUser> = safeCall {
        http.get("${normalizeBaseUrl(baseUrl)}/Users/Public").body<List<PublicUserDto>>().map { ServerUser(it.id, it.name, it.hasPassword) }
    }

    override suspend fun libraries(session: SourceSession): List<Library> = safeCall {
        get<ItemsResultDto>(session, routes.views(session.userId)).items.map { it.toLibrary(session) }
    }

    override suspend fun items(session: SourceSession, query: ItemQuery): ItemPage = safeCall {
        val result = get<ItemsResultDto>(session, routes.items(session.userId)) {
            parameter("ParentId", query.parentId?.value)
            parameter("StartIndex", query.startIndex)
            parameter("Limit", query.limit)
            parameter("Fields", "Overview,ProductionYear,UserData,UserDataLastPlayedDate,PremiereDate,SortName,DateCreated,ProviderIds")
            if (query.itemTypes.isNotEmpty()) {
                parameter("Recursive", true)
                parameter("IncludeItemTypes", query.itemTypes.embyTypes)
            }
            if (query.ids.isNotEmpty()) parameter("Ids", query.ids.joinToString(",") { it.value })
            query.sort?.let { sort(it) } ?: parameter("SortBy", "ParentIndexNumber,IndexNumber,SortName")
            filters(query.filters)
        }
        ItemPage(withCollages(session, result.items.map { it.toMediaItem(session) }), result.totalRecordCount)
    }

    private suspend fun withCollages(session: SourceSession, items: List<MediaItem>): List<MediaItem> = coroutineScope {
        items.map { item ->
            async { if (item.isGroup) withCollage(session, item) else item }
        }.awaitAll()
    }

    private suspend fun collageUrls(session: SourceSession, collectionId: ItemId): List<String> = runCatching {
        list(session, routes.items(session.userId), COLLAGE_SIZE) {
            parameter("ParentId", collectionId.value)
            parameter("ImageTypes", "Primary")
            sort(ItemSort(SortField.ReleaseDate, descending = false))
        }.mapNotNull { it.posterUrl }
    }.getOrDefault(emptyList())

    private suspend fun withCollage(session: SourceSession, item: MediaItem): MediaItem {
        val urls = collageUrls(session, item.id)
        return if (urls.isEmpty()) item else item.copy(posterUrl = null, collageUrls = urls)
    }

    private val MediaItem.isGroup: Boolean
        get() = type == MediaItemType.Collection || type == MediaItemType.Playlist

    override suspend fun genres(session: SourceSession, parentId: ItemId, itemTypes: Set<MediaItemType>): List<String> = safeCall {
        get<ItemsResultDto>(session, "Genres") {
            parameter("UserId", session.userId)
            parameter("ParentId", parentId.value)
            parameter("IncludeItemTypes", itemTypes.embyTypes)
            parameter("SortBy", "SortName")
        }.items.mapNotNull { it.name }
    }

    override suspend fun extras(session: SourceSession, id: ItemId): List<MediaItem> = safeCall {
        val trailers = get<List<BaseItemDto>>(session, routes.localTrailers(session.userId, id.value)) { parameter("Fields", LIST_FIELDS) }
        val features = get<List<BaseItemDto>>(session, routes.specialFeatures(session.userId, id.value)) { parameter("Fields", LIST_FIELDS) }
        (trailers + features).map { it.toMediaItem(session) }
    }

    override suspend fun collectionsContaining(session: SourceSession, id: ItemId): List<MediaItem> = safeCall {
        list(session, routes.items(session.userId), COLLECTIONS_LIMIT) {
            parameter("Recursive", true)
            parameter("IncludeItemTypes", MediaItemType.Collection.embyType)
            parameter("ListItemIds", id.value)
        }
    }

    override suspend fun playlistItems(session: SourceSession, playlistId: ItemId): List<MediaItem> = safeCall {
        get<ItemsResultDto>(session, "Playlists/${playlistId.value}/Items") {
            parameter("UserId", session.userId)
            parameter("Fields", LIST_FIELDS)
        }.items.map { it.toMediaItem(session) }
    }

    override suspend fun similar(session: SourceSession, id: ItemId, limit: Int): List<MediaItem> = safeCall {
        list(session, "Items/${id.value}/Similar", limit) { parameter("UserId", session.userId) }
    }

    override suspend fun person(session: SourceSession, id: ItemId): PersonProfile = safeCall {
        get<BaseItemDto>(session, routes.item(session.userId, id.value)).toPersonProfile(session)
    }

    override suspend fun personItems(session: SourceSession, id: ItemId): List<MediaItem> = safeCall {
        list(session, routes.items(session.userId), PERSON_ITEMS_LIMIT) {
            parameter("Recursive", true)
            parameter("PersonIds", id.value)
            parameter("IncludeItemTypes", setOf(MediaItemType.Movie, MediaItemType.Series).embyTypes)
            parameter("SortBy", "PremiereDate,ProductionYear,SortName")
            parameter("SortOrder", "Descending")
        }
    }

    override suspend fun item(session: SourceSession, id: ItemId): MediaItem = safeCall {
        get<BaseItemDto>(session, routes.item(session.userId, id.value)).toMediaItem(session)
    }

    override suspend fun itemsWithProviderIds(session: SourceSession, type: MediaItemType, providerIds: Map<String, String>): List<MediaItem> =
        if (providerIds.isEmpty()) emptyList() else safeCall {
            list(session, routes.items(session.userId), PROVIDER_MATCH_LIMIT) {
                parameter("Recursive", true)
                parameter("IncludeItemTypes", type.embyType)
                parameter("AnyProviderIdEquals", providerIds.entries.joinToString(",") { (name, id) -> "$name.$id" })
            }
        }

    override suspend fun episodes(session: SourceSession, seriesId: ItemId, seasonId: ItemId?): List<MediaItem> = safeCall {
        get<ItemsResultDto>(session, "Shows/${seriesId.value}/Episodes") {
            parameter("UserId", session.userId)
            parameter("SeasonId", seasonId?.value)
            parameter("Fields", "$LIST_FIELDS,CommunityRating")
        }.items.map { it.toMediaItem(session) }
    }

    override suspend fun continueWatching(session: SourceSession, limit: Int): List<MediaItem> = safeCall {
        list(session, if (session.maxRating == null) routes.resume(session.userId) else routes.items(session.userId), limit) {
            parameter("Recursive", true)
            parameter("MediaTypes", "Video")
            if (session.maxRating != null) {
                parameter("Filters", "IsResumable")
                parameter("SortBy", "DatePlayed")
                parameter("SortOrder", "Descending")
            }
        }
    }

    override suspend fun nextUp(session: SourceSession, limit: Int, seriesId: ItemId?): List<MediaItem> = safeCall {
        list(session, "Shows/NextUp", limit) {
            parameter("UserId", session.userId)
            parameter("SeriesId", seriesId?.value)
        }
    }

    override suspend fun nextEpisode(session: SourceSession, episode: MediaItem): MediaItem? = safeCall {
        val seriesId = episode.details.seriesId ?: return@safeCall null
        get<ItemsResultDto>(session, "Shows/${seriesId.value}/Episodes") {
            parameter("UserId", session.userId)
            parameter("StartItemId", episode.id.value)
            parameter("Limit", NEXT_EPISODE_WINDOW)
            parameter("Fields", LIST_FIELDS)
        }.items.map { it.toMediaItem(session) }
            .dropWhile { it.id == episode.id }
            .firstOrNull { episode.episodeNumber == null || it.episodeNumber != null }
    }

    override suspend fun previousEpisode(session: SourceSession, episode: MediaItem): MediaItem? = safeCall {
        val seriesId = episode.details.seriesId ?: return@safeCall null
        get<ItemsResultDto>(session, "Shows/${seriesId.value}/Episodes") {
            parameter("UserId", session.userId)
            parameter("AdjacentTo", episode.id.value)
            parameter("Fields", LIST_FIELDS)
        }.items.map { it.toMediaItem(session) }
            .takeWhile { it.id != episode.id }
            .lastOrNull { episode.episodeNumber == null || it.episodeNumber != null }
    }

    override suspend fun recentlyAdded(session: SourceSession, limit: Int, parentId: ItemId?): List<MediaItem> = safeCall {
        if (session.maxRating != null) return@safeCall ratedRecentlyAdded(session, limit, parentId)
        get<List<BaseItemDto>>(session, routes.latest(session.userId)) {
            parameter("ParentId", parentId?.value)
            parameter("Limit", limit)
            parameter("Fields", LIST_FIELDS)
        }.map { it.toMediaItem(session) }
    }

    override suspend fun unwatchedPicks(session: SourceSession, limit: Int): List<MediaItem> = coroutineScope {
        if (session.maxRating != null) return@coroutineScope randomPicks(session, limit)
        val recommended = async { orNone { recommendations(session, limit) } }
        val others = async { orNone { suggestions(session, limit) }.ifEmpty { randomPicks(session, limit) } }
        (recommended.await().shuffled().take(limit / 2) + others.await()).distinctBy { it.id }.take(limit)
    }

    protected open suspend fun suggestions(session: SourceSession, limit: Int): List<MediaItem> = emptyList()

    private suspend fun orNone(load: suspend () -> List<MediaItem>): List<MediaItem> = try {
        load()
    } catch (_: AppException) {
        emptyList()
    }

    private suspend fun recommendations(session: SourceSession, limit: Int): List<MediaItem> = safeCall {
        get<List<RecommendationDto>>(session, "Movies/Recommendations") {
            parameter("UserId", session.userId)
            parameter("CategoryLimit", limit / 2)
            parameter("ItemLimit", RECOMMENDATIONS_PER_REASON)
            parameter("Fields", LIST_FIELDS)
        }.flatMap { group -> group.items.map { it.toMediaItem(session).copy(suggestion = group.suggestion) } }
            .filterNot { it.userData.played }
            .distinctBy { it.id }
    }

    private suspend fun randomPicks(session: SourceSession, limit: Int): List<MediaItem> = safeCall {
        get<ItemsResultDto>(session, routes.items(session.userId)) {
            parameter("Recursive", true)
            parameter("IncludeItemTypes", "Movie,Series")
            parameter("Filters", "IsUnplayed")
            parameter("SortBy", "Random")
            parameter("Limit", limit)
            parameter("Fields", "$LIST_FIELDS,ChildCount")
        }.items.map { it.toMediaItem(session) }
    }

    protected suspend fun userSuggestions(session: SourceSession, limit: Int): List<MediaItem> = safeCall {
        get<ItemsResultDto>(session, "Users/${session.userId}/Suggestions") {
            parameter("IncludeItemTypes", "Movie,Series")
            parameter("Filters", "IsUnplayed")
            parameter("Limit", limit)
            parameter("Fields", "$LIST_FIELDS,ChildCount")
        }.items.map { it.toMediaItem(session).copy(suggestion = Suggestion()) }.filterNot { it.userData.played }
    }

    private suspend fun ratedRecentlyAdded(session: SourceSession, limit: Int, parentId: ItemId?): List<MediaItem> =
        list(session, routes.items(session.userId), limit) {
            parameter("ParentId", parentId?.value)
            parameter("Recursive", true)
            parameter("IncludeItemTypes", "Movie,Series,Video")
            parameter("SortBy", "DateLastContentAdded,DateCreated")
            parameter("SortOrder", "Descending")
        }

    override suspend fun search(session: SourceSession, term: String, limit: Int): List<MediaItem> = safeCall {
        list(session, routes.items(session.userId), limit) {
            parameter("SearchTerm", term)
            parameter("Recursive", true)
            parameter("IncludeItemTypes", "Movie,Series,Episode")
        }
    }

    override suspend fun titles(session: SourceSession): List<MediaItem> = safeCall {
        get<ItemsResultDto>(session, routes.items(session.userId)) {
            parameter("Recursive", true)
            parameter("IncludeItemTypes", "Movie,Series")
            parameter("Fields", TITLE_FIELDS)
            parameter("EnableUserData", false)
        }.items.map { it.toMediaItem(session) }
    }

    override suspend fun people(session: SourceSession, term: String, limit: Int): List<Person> = safeCall {
        get<ItemsResultDto>(session, "Persons") {
            parameter("UserId", session.userId)
            parameter("SearchTerm", term)
            parameter("Limit", limit)
        }.items.map { it.toPerson(session) }
    }

    override suspend fun streamEndpoint(session: SourceSession, item: MediaItem, version: MediaVersion) = StreamEndpoint(
        url = "${session.baseUrl}/Videos/${item.id.value}/stream.${version.container}?Static=true&MediaSourceId=${version.id.value}&$tokenParameter=${session.accessToken}",
        headers = streamHeaders(session),
    )

    override suspend fun transcodeEndpoint(session: SourceSession, item: MediaItem, version: MediaVersion, request: TranscodeRequest) =
        StreamEndpoint(
            url = URLBuilder("${session.baseUrl}/Videos/${item.id.value}/master.m3u8").apply {
                transcodeParameters(session, version, request).forEach { (name, value) -> parameters.append(name, value) }
            }.buildString(),
            headers = emptyMap(),
        )

    override suspend fun stopTranscode(session: SourceSession, playSessionId: String) {
        safeCall {
            http.delete("${session.baseUrl}/Videos/ActiveEncodings") {
                authorize(session.deviceId, session.accessToken)
                parameter("DeviceId", session.deviceId)
                parameter("PlaySessionId", playSessionId)
            }
        }
    }

    override suspend fun subtitleEndpoint(session: SourceSession, item: MediaItem, version: MediaVersion, stream: MediaStream) =
        StreamEndpoint(
            url = "${session.baseUrl}/Videos/${item.id.value}/${version.id.value}/Subtitles/${stream.index}/Stream.${SubtitleFormat.forCodec(stream.codec).extension}",
            headers = streamHeaders(session),
        )

    override suspend fun subtitles(session: SourceSession, endpoint: StreamEndpoint): String = safeCall {
        http.get(endpoint.url) { endpoint.headers.forEach { (name, value) -> header(name, value) } }.bodyAsText()
    }

    override suspend fun trickplayImages(session: SourceSession, item: MediaItem, version: MediaVersion): TrickplayImages? = safeCall {
        http.prepareGet("${session.baseUrl}/Videos/${item.id.value}/index.bif") {
            authorize(session.deviceId, session.accessToken)
            parameter("MediaSourceId", version.id.value)
            parameter("Width", TRICKPLAY_WIDTH)
        }.execute { it.bodyUpTo(TRICKPLAY_MAX_BYTES) }?.let(TrickplayImages::Bif)
    }

    private suspend fun HttpResponse.bodyUpTo(maxBytes: Long): ByteArray? =
        bodyAsChannel().readRemaining(maxBytes + 1).use { body -> if (body.request(maxBytes + 1)) null else body.readByteArray() }

    override suspend fun probeOnLocalNetwork(baseUrl: String, certificateHost: String): ServerProbe? =
        localProbes.probe(certificateHost) { it.identify(baseUrl) }

    override suspend fun reportPlayback(session: SourceSession, report: PlaybackReport) {
        safeCall {
            http.post("${session.baseUrl}/${report.event.path}") {
                authorize(session.deviceId, session.accessToken)
                contentType(ContentType.Application.Json)
                setBody(report.toDto())
            }
        }
    }

    override suspend fun setPlayed(session: SourceSession, id: ItemId, played: Boolean, playedAt: Instant?) {
        toggle(session, routes.played(session.userId, id.value), played) {
            if (played) parameter("DatePlayed", playedAt?.let(::playedDate))
        }
    }

    override suspend fun setFavorite(session: SourceSession, id: ItemId, favorite: Boolean) {
        toggle(session, routes.favorite(session.userId, id.value), favorite)
    }

    override suspend fun addToCollection(session: SourceSession, collectionId: ItemId, id: ItemId) {
        safeCall {
            http.post("${session.baseUrl}/Collections/${collectionId.value}/Items") {
                authorize(session.deviceId, session.accessToken)
                parameter("Ids", id.value)
            }
        }
    }

    override suspend fun createCollection(session: SourceSession, name: String, id: ItemId?) {
        safeCall {
            http.post("${session.baseUrl}/Collections") {
                authorize(session.deviceId, session.accessToken)
                parameter("Name", name)
                id?.let { parameter("Ids", it.value) }
            }
        }
    }

    override suspend fun canChangeArtwork(session: SourceSession): Boolean = safeCall {
        get<UserDto>(session, "Users/${session.userId}").policy?.isAdministrator == true
    }

    override suspend fun artworkOptions(session: SourceSession, id: ItemId, kind: ArtworkKind): List<ArtworkOption> = safeCall {
        get<RemoteImagesDto>(session, "Items/${id.value}/RemoteImages") { parameter("Type", kind.imageType) }
            .images.mapNotNull { it.toArtworkOption() }
    }

    override suspend fun setArtwork(session: SourceSession, id: ItemId, kind: ArtworkKind, option: ArtworkOption) {
        safeCall {
            val oldBackdrops = if (kind == ArtworkKind.Backdrop) backdropTags(session, id) else emptyList()
            http.post("${session.baseUrl}/Items/${id.value}/RemoteImages/Download") {
                authorize(session.deviceId, session.accessToken)
                parameter("Type", kind.imageType)
                parameter("ImageUrl", option.url)
                parameter("ProviderName", option.providerName)
            }
            if (oldBackdrops.isNotEmpty()) showNewBackdrop(session, id, oldBackdrops, backdropTags(session, id))
        }
    }

    protected open suspend fun showNewBackdrop(session: SourceSession, id: ItemId, oldTags: List<String>, tags: List<String>) {
        if (tags.size <= oldTags.size) return
        http.post("${backdropUrl(session, id, tags.lastIndex)}/Index") {
            authorize(session.deviceId, session.accessToken)
            parameter("NewIndex", 0)
        }
    }

    protected suspend fun deleteBackdrop(session: SourceSession, id: ItemId, index: Int) {
        http.delete(backdropUrl(session, id, index)) { authorize(session.deviceId, session.accessToken) }
    }

    private fun backdropUrl(session: SourceSession, id: ItemId, index: Int) = "${session.baseUrl}/Items/${id.value}/Images/Backdrop/$index"

    private suspend fun backdropTags(session: SourceSession, id: ItemId): List<String> =
        get<BaseItemDto>(session, routes.item(session.userId, id.value)).backdropImageTags

    private val ArtworkKind.imageType: String
        get() = when (this) {
            ArtworkKind.Poster -> "Primary"
            ArtworkKind.Landscape -> "Thumb"
            ArtworkKind.Backdrop -> "Backdrop"
            ArtworkKind.Logo -> "Logo"
        }

    private suspend fun toggle(session: SourceSession, path: String, isOn: Boolean, configure: HttpRequestBuilder.() -> Unit = {}) {
        safeCall {
            val url = "${session.baseUrl}/$path"
            val request: HttpRequestBuilder.() -> Unit = {
                authorize(session.deviceId, session.accessToken)
                configure()
            }
            if (isOn) http.post(url, request) else http.delete(url, request)
        }
    }

    private fun transcodeParameters(session: SourceSession, version: MediaVersion, request: TranscodeRequest) = buildMap {
        put("MediaSourceId", version.id.value)
        put("PlaySessionId", request.playSessionId)
        put("DeviceId", session.deviceId)
        put(tokenParameter, session.accessToken)
        putAll(conversionParameters(request.conversion))
        put("MinSegments", "1")
        put("BreakOnNonKeyFrames", "True")
        request.audioStreamIndex?.let { put("AudioStreamIndex", it.toString()) }
        request.burnedSubtitleIndex?.let {
            put("SubtitleStreamIndex", it.toString())
            put("SubtitleMethod", "Encode")
            put("SegmentLength", BURN_IN_SEGMENT_SECONDS.toString())
        }
    }

    private fun conversionParameters(conversion: Conversion) = buildMap {
        val audioBitrate = TRANSCODE_AUDIO_BITRATE_PER_CHANNEL * conversion.audioChannels
        put("VideoCodec", conversion.copiedVideoCodec ?: Conversion.VIDEO_CODEC)
        put("AllowVideoStreamCopy", conversion.copiesVideo.toString())
        put("AudioCodec", conversion.copiedAudioCodec ?: Conversion.AUDIO_CODEC)
        put("AllowAudioStreamCopy", conversion.copiesAudio.toString())
        put("AudioBitrate", audioBitrate.toString())
        put("TranscodingMaxAudioChannels", conversion.audioChannels.toString())
        put("SegmentContainer", if (conversion.copiesVideo) "mp4" else "ts")
        conversion.maxBitrate?.let { put("VideoBitrate", (it - audioBitrate).toString()) }
        conversion.maxHeight?.let { put("MaxHeight", it.toString()) }
    }

    private val PlaybackEvent.path: String
        get() = when (this) {
            PlaybackEvent.Started -> "Sessions/Playing"
            PlaybackEvent.Progress -> "Sessions/Playing/Progress"
            PlaybackEvent.Stopped -> "Sessions/Playing/Stopped"
        }

    protected suspend fun list(
        session: SourceSession,
        path: String,
        limit: Int,
        configure: HttpRequestBuilder.() -> Unit = {},
    ): List<MediaItem> = get<ItemsResultDto>(session, path) {
        parameter("Limit", limit)
        parameter("Fields", LIST_FIELDS)
        configure()
    }.items.map { it.toMediaItem(session) }

    private suspend inline fun <reified T> get(
        session: SourceSession,
        path: String,
        crossinline configure: HttpRequestBuilder.() -> Unit = {},
    ): T = request(session, path) { configure() }.body()

    protected suspend fun request(session: SourceSession, path: String, configure: HttpRequestBuilder.() -> Unit = {}): HttpResponse =
        http.get("${session.baseUrl}/$path") {
            authorize(session.deviceId, session.accessToken)
            parameter("MaxOfficialRating", session.maxRating?.label)
            configure()
        }

    private fun HttpRequestBuilder.authorize(deviceId: String, token: String?) {
        header(authorizationHeader, authorizationValue(deviceId, token))
    }

    protected fun authorizationValue(deviceId: String, token: String?): String = buildList {
        add("Client=\"${client.appName}\"")
        add("Device=\"${client.deviceName}\"")
        add("DeviceId=\"$deviceId\"")
        add("Version=\"${client.appVersion}\"")
        token?.let { add("Token=\"$it\"") }
    }.joinToString(", ", prefix = "MediaBrowser ")
}

private const val TRANSCODE_AUDIO_BITRATE_PER_CHANNEL = 96_000L
private const val BURN_IN_SEGMENT_SECONDS = 10
private const val TRICKPLAY_WIDTH = 320
private const val TRICKPLAY_MAX_BYTES = 32L shl 20
private const val COLLECTIONS_LIMIT = 10
private const val PROVIDER_MATCH_LIMIT = 5
private const val PERSON_ITEMS_LIMIT = 300
private const val COLLAGE_SIZE = 4
private const val NEXT_EPISODE_WINDOW = 30
private const val SURROUND_LAYOUTS = "5.1,6.1,7.1"
private const val TITLE_FIELDS = "ProductionYear,SortName,Genres,ChildCount,CommunityRating,ProviderIds"
private const val RECOMMENDATIONS_PER_REASON = 4
private const val LIST_FIELDS = "Overview,ProductionYear,UserData,DateCreated,MediaSources,ProviderIds"

internal fun normalizeBaseUrl(input: String): String {
    val trimmed = input.trim().trimEnd('/')
    return if ("://" in trimmed) trimmed else "http://$trimmed"
}

private val Set<MediaItemType>.embyTypes: String get() = joinToString(",") { it.embyType }

private fun HttpRequestBuilder.sort(sort: ItemSort) {
    parameter("SortBy", listOfNotNull(sort.field.embySortBy, "SortName".takeIf { sort.field != SortField.Name }).joinToString(","))
    parameter("SortOrder", if (sort.descending) "Descending" else "Ascending")
}

private fun HttpRequestBuilder.filters(filters: ItemFilters) {
    parameter("Genres", filters.genres.takeIf { it.isNotEmpty() }?.joinToString("|"))
    parameter("MinWidth", filters.resolutions.minOfOrNull { it.minWidth })
    parameter("MaxWidth", filters.resolutions.takeIf { it.isNotEmpty() && it.all { r -> r.maxWidth != null } }?.maxOf { it.maxWidth!! })
    parameter("ExtendedVideoTypes", filters.ranges.takeIf { it.isNotEmpty() }?.joinToString(",") { it.embyVideoType })
    if (SoundFeature.TrueHD in filters.sounds) parameter("AudioCodecs", "truehd")
    if (SoundFeature.Surround in filters.sounds) parameter("AudioLayouts", SURROUND_LAYOUTS)
    parameter("Filters", listOfNotNull(filters.watchState?.embyFilter, "IsFavorite".takeIf { filters.isFavorite }).joinToString(",").ifEmpty { null })
}

private val SortField.embySortBy: String
    get() = when (this) {
        SortField.Name -> "SortName"
        SortField.DateAdded -> "DateCreated"
        SortField.ReleaseDate -> "PremiereDate,ProductionYear"
        SortField.Rating -> "CommunityRating"
        SortField.Runtime -> "Runtime"
    }

private val VideoRange.embyVideoType: String
    get() = when (this) {
        VideoRange.DolbyVision -> "DolbyVision"
        VideoRange.HDR10Plus -> "Hdr10Plus"
        VideoRange.HDR10 -> "Hdr10"
    }

private val WatchState.embyFilter: String
    get() = when (this) {
        WatchState.Unwatched -> "IsUnplayed"
        WatchState.InProgress -> "IsResumable"
        WatchState.Watched -> "IsPlayed"
    }
