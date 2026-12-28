package studio.gooofy.arclight.core.model

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.time.Instant

const val PROBE_TIMEOUT = 2_000L
const val NEW_SERVER_PROBE_TIMEOUT = 8_000L

interface SourceConnector {
    val kind: SourceKind

    suspend fun authenticate(request: AuthRequest): SourceSession
    suspend fun probe(baseUrl: String, timeoutMillis: Long = PROBE_TIMEOUT): ServerProbe?
    suspend fun publicUsers(baseUrl: String): List<ServerUser>
    suspend fun users(session: SourceSession): List<ServerUser> = publicUsers(session.baseUrl)
    suspend fun signIn(session: SourceSession, username: String, password: String, deviceId: String): SourceSession =
        authenticate(AuthRequest(session.baseUrl, username, password, deviceId))
    suspend fun currentAddresses(session: SourceSession): List<String> = emptyList()
    suspend fun libraries(session: SourceSession): List<Library>
    suspend fun items(session: SourceSession, query: ItemQuery): ItemPage
    suspend fun genres(session: SourceSession, parentId: ItemId, itemTypes: Set<MediaItemType>): List<String>
    suspend fun item(session: SourceSession, id: ItemId): MediaItem
    suspend fun itemsWithProviderIds(session: SourceSession, type: MediaItemType, providerIds: Map<String, String>): List<MediaItem>
    suspend fun extras(session: SourceSession, id: ItemId): List<MediaItem>
    suspend fun collectionsContaining(session: SourceSession, id: ItemId): List<MediaItem>
    suspend fun playlistItems(session: SourceSession, playlistId: ItemId): List<MediaItem>
    suspend fun similar(session: SourceSession, id: ItemId, limit: Int): List<MediaItem>
    suspend fun person(session: SourceSession, id: ItemId): PersonProfile
    suspend fun personItems(session: SourceSession, id: ItemId): List<MediaItem>
    suspend fun episodes(session: SourceSession, seriesId: ItemId, seasonId: ItemId?): List<MediaItem>
    suspend fun continueWatching(session: SourceSession, limit: Int): List<MediaItem>
    suspend fun nextUp(session: SourceSession, limit: Int, seriesId: ItemId? = null): List<MediaItem>
    suspend fun nextEpisode(session: SourceSession, episode: MediaItem): MediaItem?
    suspend fun previousEpisode(session: SourceSession, episode: MediaItem): MediaItem?
    suspend fun recentlyAdded(session: SourceSession, limit: Int, parentId: ItemId? = null): List<MediaItem>
    suspend fun unwatchedPicks(session: SourceSession, limit: Int): List<MediaItem>
    suspend fun search(session: SourceSession, term: String, limit: Int): List<MediaItem>
    suspend fun titles(session: SourceSession): List<MediaItem>
    suspend fun people(session: SourceSession, term: String, limit: Int): List<Person>
    suspend fun streamEndpoint(session: SourceSession, item: MediaItem, version: MediaVersion): StreamEndpoint
    suspend fun transcodeEndpoint(session: SourceSession, item: MediaItem, version: MediaVersion, request: TranscodeRequest): StreamEndpoint
    suspend fun stopTranscode(session: SourceSession, playSessionId: String)
    suspend fun subtitleEndpoint(session: SourceSession, item: MediaItem, version: MediaVersion, stream: MediaStream): StreamEndpoint
    suspend fun subtitles(session: SourceSession, endpoint: StreamEndpoint): String
    suspend fun trickplayImages(session: SourceSession, item: MediaItem, version: MediaVersion): TrickplayImages?
    suspend fun reportPlayback(session: SourceSession, report: PlaybackReport)
    suspend fun setPlayed(session: SourceSession, id: ItemId, played: Boolean, playedAt: Instant? = null)
    suspend fun setFavorite(session: SourceSession, id: ItemId, favorite: Boolean)
    suspend fun addToCollection(session: SourceSession, collectionId: ItemId, id: ItemId)
    suspend fun createCollection(session: SourceSession, name: String, id: ItemId?)
    suspend fun canChangeArtwork(session: SourceSession): Boolean = false
    suspend fun artworkOptions(session: SourceSession, id: ItemId, kind: ArtworkKind): List<ArtworkOption> = emptyList()
    suspend fun setArtwork(session: SourceSession, id: ItemId, kind: ArtworkKind, option: ArtworkOption) = Unit
    suspend fun probeOnLocalNetwork(baseUrl: String, certificateHost: String): ServerProbe?
}

class SourceConnectors(connectors: List<SourceConnector>) {
    private val byKind = connectors.associateBy { it.kind }

    operator fun get(kind: SourceKind): SourceConnector =
        byKind[kind] ?: error("No connector registered for $kind")

    suspend fun identify(baseUrl: String): IdentifiedServer? = coroutineScope {
        byKind.values.map { connector -> async { connector.probe(baseUrl, NEW_SERVER_PROBE_TIMEOUT)?.let { IdentifiedServer(connector.kind, it.serverId) } } }
            .awaitAll()
            .firstNotNullOfOrNull { it }
    }

    suspend fun discoverAt(address: String): DiscoveredServer? = coroutineScope {
        byKind.values.filterNot { it.kind.linksAccount }
            .map { connector -> async { connector.probeOnLocalNetwork(address, certificateHost = "")?.let { DiscoveredServer(connector.kind, it.serverId, it.name ?: address, address) } } }
            .awaitAll()
            .firstNotNullOfOrNull { it }
    }
}
