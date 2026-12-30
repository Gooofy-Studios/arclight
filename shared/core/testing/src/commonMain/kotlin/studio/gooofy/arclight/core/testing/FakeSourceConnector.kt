package studio.gooofy.arclight.core.testing

import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.ArtworkOption
import studio.gooofy.arclight.core.model.AuthRequest
import studio.gooofy.arclight.core.model.ContentRating
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemPage
import studio.gooofy.arclight.core.model.ItemQuery
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.model.PersonProfile
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.ServerProbe
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceConnector
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.model.TranscodeRequest
import studio.gooofy.arclight.core.model.TrickplayImages
import studio.gooofy.arclight.core.model.WatchState
import kotlin.time.Instant

class FakeSourceConnector(override val kind: SourceKind = SourceKind.Emby) : SourceConnector {

    var failure: AppError? = null
    val failingSources = mutableMapOf<SourceId, AppError>()
    val answersAfter = mutableMapOf<SourceId, Job>()
    var authenticatesAfter: Job? = null
    val probesAfter = mutableMapOf<String, Job>()

    val libraries = mutableMapOf<SourceId, List<Library>>()
    val artworkEditors = mutableSetOf<SourceId>()
    var artworkOptions: Map<ArtworkKind, List<ArtworkOption>> = emptyMap()
    val artworkChanges = mutableListOf<Triple<ItemId, ArtworkKind, ArtworkOption>>()
    var children: List<MediaItem> = emptyList()
    var seasonsFailure: AppError? = null
    val childrenByParent = mutableMapOf<ItemId, List<MediaItem>>()
    var item: MediaItem = testItem()
    var subtitleText = ""
    var trickplayImages: TrickplayImages? = null
    val continueWatching = mutableMapOf<SourceId, List<MediaItem>>()
    val nextUp = mutableMapOf<SourceId, List<MediaItem>>()
    val seriesNextUp = mutableMapOf<ItemId, List<MediaItem>>()
    val seasonEpisodes = mutableMapOf<ItemId, List<MediaItem>>()
    val seriesEpisodes = mutableMapOf<ItemId, List<MediaItem>>()
    val catalog = mutableMapOf<SourceId, List<MediaItem>>()
    val providerLookups = mutableListOf<SourceId>()
    val items = mutableMapOf<ItemId, MediaItem>()
    val nextEpisodes = mutableMapOf<ItemId, MediaItem>()
    val previousEpisodes = mutableMapOf<ItemId, MediaItem>()
    val recentlyAdded = mutableMapOf<SourceId, List<MediaItem>>()
    val unwatchedPicks = mutableMapOf<SourceId, List<MediaItem>>()
    val libraryRecentlyAdded = mutableMapOf<ItemId, List<MediaItem>>()
    val searchResults = mutableMapOf<SourceId, List<MediaItem>>()
    val titles = mutableMapOf<SourceId, List<MediaItem>>()
    val searchPeople = mutableMapOf<SourceId, List<Person>>()
    val genres = mutableMapOf<ItemId, List<String>>()
    val extras = mutableMapOf<ItemId, List<MediaItem>>()
    val similar = mutableMapOf<ItemId, List<MediaItem>>()
    val people = mutableMapOf<ItemId, PersonProfile>()
    val personItems = mutableMapOf<ItemId, List<MediaItem>>()
    val collections = mutableMapOf<ItemId, List<MediaItem>>()
    val playlists = mutableMapOf<ItemId, List<MediaItem>>()

    val probes = mutableMapOf<String, ServerProbe>()
    val probeDelays = mutableMapOf<String, Long>()
    var probeCount = 0
    val localProbes = mutableMapOf<String, ServerProbe>()
    var localProbesHang = false
    var localProbeMisses = 0
    var currentAddresses = emptyList<String>()
    val publicUsers = mutableMapOf<String, List<ServerUser>>()
    val passwords = mutableMapOf<String, String>()
    val ratingsSeen = mutableListOf<ContentRating?>()
    val authRequests = mutableListOf<AuthRequest>()
    val itemQueries = mutableListOf<ItemQuery>()
    val searchTerms = mutableListOf<String>()
    val transcodeRequests = mutableListOf<TranscodeRequest>()
    val stoppedTranscodes = mutableListOf<String>()
    val reports = mutableListOf<Pair<SourceId, PlaybackReport>>()
    val playedChanges = mutableListOf<Pair<ItemId, Boolean>>()
    val playedDates = mutableMapOf<ItemId, Instant?>()
    val favoriteChanges = mutableListOf<Pair<ItemId, Boolean>>()
    val collectionAdds = mutableListOf<Pair<ItemId, ItemId>>()
    val createdCollections = mutableListOf<Pair<String, ItemId?>>()

    override suspend fun authenticate(request: AuthRequest): SourceSession {
        authenticatesAfter?.join()
        failure?.let { throw AppException(it) }
        authRequests += request
        passwords[request.username]?.let { if (it != request.password) throw AppException(AppError.Unauthorized) }
        val users = publicUsers[request.baseUrl].orEmpty()
        val user = users.firstOrNull { it.name == request.username }
        val serverId = probes[request.baseUrl]?.serverId
        return if (user == null) testSession(baseUrl = request.baseUrl, deviceId = request.deviceId).copy(kind = kind, serverId = serverId)
        else testSession(id = "${request.baseUrl}:${user.id}", baseUrl = request.baseUrl, deviceId = request.deviceId).copy(kind = kind, userId = user.id, serverId = serverId)
    }

    override suspend fun publicUsers(baseUrl: String): List<ServerUser> {
        failure?.let { throw AppException(it) }
        return publicUsers[baseUrl].orEmpty()
    }

    override suspend fun currentAddresses(session: SourceSession): List<String> = currentAddresses

    override suspend fun probe(baseUrl: String, timeoutMillis: Long): ServerProbe? {
        probeCount++
        probesAfter[baseUrl]?.join()
        val answersAfter = probeDelays[baseUrl] ?: 0
        delay(minOf(answersAfter, timeoutMillis))
        return probes[baseUrl].takeIf { answersAfter < timeoutMillis }
    }

    override suspend fun libraries(session: SourceSession) = answer(session) {
        libraries[session.sourceId].orEmpty()
    }

    override suspend fun items(session: SourceSession, query: ItemQuery) = answer(session) {
        seasonsFailure?.let { throw AppException(it) }
        itemQueries += query
        val items = when {
            query.ids.isNotEmpty() -> query.ids.mapNotNull { listedTitle(session.sourceId, it) }
            query.parentId == null && query.filters.watchState == WatchState.Watched -> watched(session.sourceId, query.itemTypes)
            else -> query.parentId?.let(childrenByParent::get) ?: children
        }
        ItemPage(items.drop(query.startIndex).take(query.limit), items.size)
    }

    override suspend fun genres(session: SourceSession, parentId: ItemId, itemTypes: Set<MediaItemType>) = answer(session) {
        genres[parentId].orEmpty()
    }

    override suspend fun extras(session: SourceSession, id: ItemId) = answer(session) { extras[id].orEmpty() }

    override suspend fun collectionsContaining(session: SourceSession, id: ItemId) = answer(session) { collections[id].orEmpty() }

    override suspend fun playlistItems(session: SourceSession, playlistId: ItemId) = answer(session) { playlists[playlistId].orEmpty() }

    override suspend fun similar(session: SourceSession, id: ItemId, limit: Int) = answer(session) { similar[id].orEmpty().take(limit) }

    override suspend fun person(session: SourceSession, id: ItemId) = answer(session) { people.getValue(id) }

    override suspend fun personItems(session: SourceSession, id: ItemId) = answer(session) { personItems[id].orEmpty() }

    override suspend fun item(session: SourceSession, id: ItemId) = answer(session) { items[id] ?: listedItem(id) ?: item }

    private fun watched(sourceId: SourceId, types: Set<MediaItemType>): List<MediaItem> =
        (titles[sourceId].orEmpty() + seriesEpisodes.values.flatten()).filter { it.sourceId == sourceId && it.type in types && it.userData.played }

    private fun listedTitle(sourceId: SourceId, id: ItemId): MediaItem? = titles[sourceId]?.firstOrNull { it.id == id }

    private fun listedItem(id: ItemId): MediaItem? = (catalog.values.flatten() + seriesEpisodes.values.flatten()).firstOrNull { it.id == id }

    override suspend fun itemsWithProviderIds(session: SourceSession, type: MediaItemType, providerIds: Map<String, String>) = answer(session) {
        providerLookups += session.sourceId
        catalog[session.sourceId].orEmpty().filter { item ->
            item.type == type && providerIds.any { (name, id) -> item.providerIds[name] == id }
        }
    }

    override suspend fun episodes(session: SourceSession, seriesId: ItemId, seasonId: ItemId?) = answer(session) {
        seasonId?.let { seasonEpisodes[it].orEmpty() } ?: seriesEpisodes[seriesId] ?: seasonEpisodes.values.flatten()
    }

    override suspend fun continueWatching(session: SourceSession, limit: Int) = answer(session) {
        continueWatching[session.sourceId].orEmpty().take(limit)
    }

    override suspend fun nextUp(session: SourceSession, limit: Int, seriesId: ItemId?) = answer(session) {
        val items = if (seriesId == null) nextUp[session.sourceId] else seriesNextUp[seriesId]
        items.orEmpty().take(limit)
    }

    override suspend fun nextEpisode(session: SourceSession, episode: MediaItem) = answer(session) { nextEpisodes[episode.id] }

    override suspend fun previousEpisode(session: SourceSession, episode: MediaItem) = answer(session) { previousEpisodes[episode.id] }

    override suspend fun recentlyAdded(session: SourceSession, limit: Int, parentId: ItemId?) = answer(session) {
        val items = if (parentId == null) recentlyAdded[session.sourceId] else libraryRecentlyAdded[parentId]
        items.orEmpty().take(limit)
    }

    override suspend fun unwatchedPicks(session: SourceSession, limit: Int) = answer(session) {
        unwatchedPicks[session.sourceId].orEmpty().take(limit)
    }

    override suspend fun search(session: SourceSession, term: String, limit: Int) = answer(session) {
        searchTerms += term
        searchResults[session.sourceId].orEmpty().take(limit)
    }

    override suspend fun titles(session: SourceSession) = answer(session) { titles[session.sourceId].orEmpty() }

    override suspend fun people(session: SourceSession, term: String, limit: Int) = answer(session) {
        searchPeople[session.sourceId].orEmpty().filter { it.name.contains(term, ignoreCase = true) }.take(limit)
    }

    override suspend fun streamEndpoint(session: SourceSession, item: MediaItem, version: MediaVersion) = answer(session) {
        StreamEndpoint("direct/${version.id.value}", AUTH_HEADERS)
    }

    override suspend fun transcodeEndpoint(session: SourceSession, item: MediaItem, version: MediaVersion, request: TranscodeRequest) =
        answer(session) {
            transcodeRequests += request
            StreamEndpoint("transcode/${request.conversion.maxBitrate}/${request.audioStreamIndex}", AUTH_HEADERS)
        }

    override suspend fun stopTranscode(session: SourceSession, playSessionId: String) = answer(session) {
        stoppedTranscodes += playSessionId
        Unit
    }

    override suspend fun subtitleEndpoint(session: SourceSession, item: MediaItem, version: MediaVersion, stream: MediaStream) =
        answer(session) { StreamEndpoint("subtitles/${stream.index}", AUTH_HEADERS) }

    override suspend fun subtitles(session: SourceSession, endpoint: StreamEndpoint) = answer(session) { subtitleText }

    override suspend fun trickplayImages(session: SourceSession, item: MediaItem, version: MediaVersion) =
        answer(session) { trickplayImages }

    override suspend fun reportPlayback(session: SourceSession, report: PlaybackReport) = answer(session) {
        reports += session.sourceId to report
        Unit
    }

    override suspend fun probeOnLocalNetwork(baseUrl: String, certificateHost: String): ServerProbe? {
        if (localProbesHang) awaitCancellation()
        if (localProbeMisses > 0) {
            localProbeMisses--
            return null
        }
        return localProbes[baseUrl]
    }

    override suspend fun setPlayed(session: SourceSession, id: ItemId, played: Boolean, playedAt: Instant?) = answer(session) {
        playedChanges += id to played
        playedDates[id] = playedAt
        Unit
    }

    override suspend fun setFavorite(session: SourceSession, id: ItemId, favorite: Boolean) = answer(session) {
        favoriteChanges += id to favorite
        Unit
    }

    override suspend fun addToCollection(session: SourceSession, collectionId: ItemId, id: ItemId) = answer(session) {
        collectionAdds += collectionId to id
        Unit
    }

    override suspend fun createCollection(session: SourceSession, name: String, id: ItemId?) = answer(session) {
        createdCollections += name to id
        Unit
    }

    override suspend fun canChangeArtwork(session: SourceSession) = answer(session) { session.sourceId in artworkEditors }

    override suspend fun artworkOptions(session: SourceSession, id: ItemId, kind: ArtworkKind) = answer(session) { artworkOptions[kind].orEmpty() }

    override suspend fun setArtwork(session: SourceSession, id: ItemId, kind: ArtworkKind, option: ArtworkOption) = answer(session) {
        artworkChanges += Triple(id, kind, option)
        val url = "${session.baseUrl}/${option.url}"
        val changed = items[id] ?: item.copy(id = id, sourceId = session.sourceId)
        items[id] = if (kind == ArtworkKind.Landscape) changed.copy(thumbUrl = url) else changed.copy(posterUrl = url)
        Unit
    }

    private suspend fun <T> answer(session: SourceSession, result: () -> T): T {
        answersAfter[session.sourceId]?.join()
        (failingSources[session.sourceId] ?: failure)?.let { throw AppException(it) }
        ratingsSeen += session.maxRating
        return result()
    }

    private companion object {
        val AUTH_HEADERS = mapOf("X-Emby-Token" to "token")
    }
}
