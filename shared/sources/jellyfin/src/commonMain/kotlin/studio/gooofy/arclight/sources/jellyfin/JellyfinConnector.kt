package studio.gooofy.arclight.sources.jellyfin

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.parameter
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemPage
import studio.gooofy.arclight.core.model.ItemQuery
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.MediaMarker
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.RecentTitles
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.TrickplayImages
import studio.gooofy.arclight.core.network.safeCall
import studio.gooofy.arclight.sources.embycommon.EmbyCompatibleConnector
import studio.gooofy.arclight.sources.embycommon.ServerRoutes
import kotlin.math.abs
import kotlin.time.Instant

class JellyfinConnector(http: HttpClient, client: ClientInfo) : EmbyCompatibleConnector(http, client) {
    private val recentTitles = RecentTitles()

    override val kind = SourceKind.Jellyfin
    override val authorizationHeader = "Authorization"
    override val tokenParameter = "ApiKey"
    override val routes: ServerRoutes = JellyfinRoutes

    override fun recognizes(productName: String?): Boolean = productName?.contains(kind.label, ignoreCase = true) == true

    override fun streamHeaders(session: SourceSession): Map<String, String> =
        mapOf(authorizationHeader to authorizationValue(session.deviceId, session.accessToken))

    override fun playedDate(playedAt: Instant): String = playedAt.toString()

    override suspend fun items(session: SourceSession, query: ItemQuery): ItemPage =
        if (query.filters.ranges.isEmpty() && query.filters.sounds.isEmpty()) super.items(session, query) else ItemPage(emptyList(), 0)

    override suspend fun item(session: SourceSession, id: ItemId): MediaItem = coroutineScope {
        val markers = async { markers(session, id) }
        val item = super.item(session, id)
        if (item.versions.isEmpty()) item else item.copy(details = item.details.copy(markers = markers.await()))
    }

    private suspend fun markers(session: SourceSession, id: ItemId): List<MediaMarker> = try {
        safeCall { request(session, "MediaSegments/${id.value}").body<SegmentsDto>().items.mapNotNull { it.toMarker() } }
    } catch (_: AppException) {
        emptyList()
    }

    override suspend fun itemsWithProviderIds(session: SourceSession, type: MediaItemType, providerIds: Map<String, String>): List<MediaItem> {
        if (providerIds.isEmpty()) return emptyList()
        return recentTitles.of(session) { titles(session) }
            .filter { item -> item.type == type && providerIds.any { (name, id) -> item.providerIds[name].equals(id, ignoreCase = true) } }
    }

    override suspend fun collectionsContaining(session: SourceSession, id: ItemId): List<MediaItem> = withinRating(session) {
        safeCall { list(session, "Items/${id.value}/Collections?userId=${session.userId}", COLLECTIONS_LIMIT) }
    }

    override suspend fun playlistItems(session: SourceSession, playlistId: ItemId): List<MediaItem> =
        withinRating(session) { super.playlistItems(session, playlistId) }

    override suspend fun similar(session: SourceSession, id: ItemId, limit: Int): List<MediaItem> =
        withinRating(session) { super.similar(session, id, limit) }

    override suspend fun nextUp(session: SourceSession, limit: Int, seriesId: ItemId?): List<MediaItem> =
        withinRating(session) { super.nextUp(session, limit, seriesId) }

    private suspend fun withinRating(session: SourceSession, load: suspend () -> List<MediaItem>): List<MediaItem> {
        val items = load()
        if (session.maxRating == null || items.isEmpty()) return items
        val allowed = items.map { it.ratedId }.distinct().chunked(RATING_PAGE_SIZE)
            .flatMap { ids -> items(session, ItemQuery(parentId = null, limit = ids.size, ids = ids)).items }
            .mapTo(mutableSetOf()) { it.id }
        return items.filter { it.ratedId in allowed }
    }

    private val MediaItem.ratedId: ItemId get() = details.seriesId ?: id

    // Jellyfin doesn't store backdrops in a fixed order, so the new one is only sure to show without the old one.
    override suspend fun showNewBackdrop(session: SourceSession, id: ItemId, oldTags: List<String>, tags: List<String>) {
        val replaced = tags.indexOf(oldTags.first())
        if (tags.size > oldTags.size && replaced >= 0) deleteBackdrop(session, id, replaced)
    }

    override suspend fun trickplayImages(session: SourceSession, item: MediaItem, version: MediaVersion): TrickplayImages? = safeCall {
        val info = trickplayInfo(session, item, version) ?: return@safeCall null
        val layout = info.toLayout()
        if (layout.framesPerSheet <= 0 || layout.sheetCount !in 1..MAX_SHEETS) return@safeCall null
        val turns = Semaphore(SHEETS_AT_ONCE)
        val sheets = coroutineScope {
            (0 until layout.sheetCount).map { index -> async { turns.withPermit { sheet(session, item, version, info.width, index) } } }.awaitAll()
        }
        if (sheets.all { it == null }) null else TrickplayImages.Sheets(sheets, layout)
    }

    private suspend fun sheet(session: SourceSession, item: MediaItem, version: MediaVersion, width: Int, index: Int): ByteArray? = try {
        safeCall {
            request(session, "Videos/${item.id.value}/Trickplay/$width/$index.jpg") { parameter("mediaSourceId", version.id.value) }.body<ByteArray>()
        }
    } catch (_: AppException) {
        null
    }

    private suspend fun trickplayInfo(session: SourceSession, item: MediaItem, version: MediaVersion): TrickplayInfoDto? =
        request(session, routes.item(session.userId, item.id.value)).body<TrickplayItemDto>()
            .trickplay[version.id.value]?.values?.minByOrNull { abs(it.width - TRICKPLAY_WIDTH) }

    private companion object {
        const val TRICKPLAY_WIDTH = 320
        const val COLLECTIONS_LIMIT = 10
        const val MAX_SHEETS = 40
        const val SHEETS_AT_ONCE = 2
        const val RATING_PAGE_SIZE = 100
    }
}
