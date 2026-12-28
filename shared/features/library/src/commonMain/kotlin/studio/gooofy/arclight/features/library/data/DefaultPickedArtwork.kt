package studio.gooofy.arclight.features.library.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.player.PickedArtwork
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.features.library.domain.ArtworkPick
import studio.gooofy.arclight.features.library.domain.UnifiedLibraryRepository

internal class DefaultPickedArtwork(
    private val unified: UnifiedLibraryRepository,
    private val sources: SourceAccess,
    private val sessionStore: SessionStore,
    private val serverTitles: ServerTitles = ServerTitles(sources, sessionStore),
) : PickedArtwork {
    override val chosenServer: SourceId? get() = unified.settings.value.takeIf { it.mergesTitles }?.artworkServer?.let(::SourceId)
    override val serverChanges: Flow<Unit> =
        merge(unified.settings.map { it.artworkServer }.distinctUntilChanged().drop(1).map {}, serverTitles.lateArrivals)

    override suspend fun applyTo(items: List<MediaItem>, unreachable: Set<SourceId>): List<MediaItem> {
        val settings = unified.settings.value
        if (!settings.mergesTitles) return items
        val reachable = sessionStore.sessions.value.filter { it.sourceId !in unreachable }
        val chosen = chosenServer?.takeIf { server -> reachable.any { it.sourceId == server } }
        val titles = if (chosen == null) emptyMap() else titlesOn(chosen, items)
        if (titles.isEmpty() && settings.artworkPicks.isEmpty()) return items
        val addresses = reachable.associate { it.sourceId.value to it.baseUrl }
        return items.map { item ->
            val title = titles[item.sourceId to item.id]
            val shown = if (title == null) item else item.withArtworkOf(title)
            shown.withPicks(settings.artworkPicks, addresses, title?.sourceId ?: item.sourceId, title?.id ?: item.details.seriesId ?: item.id)
        }
    }

    private suspend fun titlesOn(chosen: SourceId, items: List<MediaItem>): Map<Pair<SourceId, ItemId>, MediaItem> {
        val others = items.filter { it.sourceId != chosen && it.type in MATCHED_TYPES }
        if (others.isEmpty()) return emptyMap()
        val index = serverTitles.on(chosen) ?: return emptyMap()
        val shows = others.filter { it.type == MediaItemType.Episode }.map { it.sourceId }.distinct().associateWith { serverTitles.on(it) }
        return others.mapNotNull { item ->
            val title = if (item.type == MediaItemType.Episode) {
                item.details.seriesId?.let { shows[item.sourceId]?.providerIdsOf(it) }?.let { index.find(MediaItemType.Series, it) }
            } else {
                index.find(item.type, item.providerIds)
            }
            title?.let { (item.sourceId to item.id) to it }
        }.toMap()
    }

    private fun MediaItem.withPicks(picks: Map<String, ArtworkPick>, addresses: Map<String, String>, sourceId: SourceId, titleId: ItemId): MediaItem =
        ArtworkKind.entries.fold(this) { shown, kind ->
            val pick = picks[pickKey(kind, sourceId, titleId)]
            val address = pick?.let { addresses[it.sourceId] }
            if (address == null) shown else shown.withArtwork(kind, address + pick.path, address + pick.largePath)
        }

    override suspend fun remember(kind: ArtworkKind, saved: List<MediaItem>, others: List<MediaItem>) {
        val pick = if (others.isEmpty()) null else savedPick(kind, saved.first())
        val picked = pick?.let { others.associate { copy -> pickKey(kind, copy.sourceId, copy.id) to it } }.orEmpty()
        val replaced = saved.map { pickKey(kind, it.sourceId, it.id) }.toSet()
        unified.setArtworkPicks(unified.settings.value.artworkPicks - replaced + picked)
        serverTitles.forget((saved + others).map { it.sourceId }.toSet())
    }

    private suspend fun savedPick(kind: ArtworkKind, copy: MediaItem): ArtworkPick? = try {
        sources.withSource(copy.sourceId) { session ->
            val item = item(session, copy.id)
            item.artworkUrl(kind)?.let { url ->
                val largeUrl = item.largePortraitArtUrl ?: url
                ArtworkPick(copy.sourceId.value, url.removePrefix(session.baseUrl), largeUrl.removePrefix(session.baseUrl))
            }
        }
    } catch (_: AppException) {
        null
    }

    private companion object {
        val MATCHED_TYPES = setOf(MediaItemType.Movie, MediaItemType.Series, MediaItemType.Episode)
    }
}

private fun pickKey(kind: ArtworkKind, sourceId: SourceId, itemId: ItemId): String = "${kind.name}/${sourceId.value}/${itemId.value}"

private fun MediaItem.artworkUrl(kind: ArtworkKind): String? = when (kind) {
    ArtworkKind.Poster -> posterUrl
    ArtworkKind.Backdrop -> backdropUrl
    ArtworkKind.Logo -> logoUrl
}

private fun MediaItem.withArtwork(kind: ArtworkKind, url: String, largeUrl: String): MediaItem {
    val belongsToSeries = details.seriesId != null
    return when (kind) {
        ArtworkKind.Poster -> if (belongsToSeries) copy(seriesPosterUrl = url, largePortraitArtUrl = largeUrl) else copy(posterUrl = url, largePortraitArtUrl = largeUrl)
        ArtworkKind.Backdrop -> if (belongsToSeries) copy(seriesBackdropUrl = url) else copy(backdropUrl = url)
        ArtworkKind.Logo -> copy(logoUrl = url)
    }
}

private fun MediaItem.withArtworkOf(title: MediaItem): MediaItem {
    val shown = copy(logoUrl = title.logoUrl ?: logoUrl, largePortraitArtUrl = title.largePortraitArtUrl ?: largePortraitArtUrl)
    return if (type == MediaItemType.Episode) {
        shown.copy(
            seriesPosterUrl = title.posterUrl ?: seriesPosterUrl,
            seriesThumbUrl = title.thumbUrl ?: seriesThumbUrl,
            seriesBackdropUrl = title.backdropUrl ?: seriesBackdropUrl,
        )
    } else {
        shown.copy(
            posterUrl = title.posterUrl ?: posterUrl,
            thumbUrl = title.thumbUrl ?: thumbUrl,
            backdropUrl = title.backdropUrl ?: backdropUrl,
        )
    }
}
