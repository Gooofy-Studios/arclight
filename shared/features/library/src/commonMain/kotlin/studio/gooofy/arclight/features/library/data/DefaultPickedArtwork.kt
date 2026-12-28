package studio.gooofy.arclight.features.library.data

import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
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
) : PickedArtwork {
    override fun applyTo(items: List<MediaItem>, unreachable: Set<SourceId>): List<MediaItem> {
        val picks = unified.settings.value.takeIf { it.mergesTitles }?.artworkPicks.orEmpty()
        if (picks.isEmpty()) return items
        val addresses = sessionStore.sessions.value.filter { it.sourceId !in unreachable }.associate { it.sourceId.value to it.baseUrl }
        return items.map { item ->
            ArtworkKind.entries.fold(item) { shown, kind ->
                val pick = picks[pickKey(kind, item.sourceId, item.details.seriesId ?: item.id)]
                val address = pick?.let { addresses[it.sourceId] }
                if (address == null) shown else shown.withArtwork(kind, address + pick.path, address + pick.largePath)
            }
        }
    }

    override suspend fun remember(kind: ArtworkKind, saved: List<MediaItem>, others: List<MediaItem>) {
        val pick = if (others.isEmpty()) null else savedPick(kind, saved.first())
        val picked = pick?.let { others.associate { copy -> pickKey(kind, copy.sourceId, copy.id) to it } }.orEmpty()
        val replaced = saved.map { pickKey(kind, it.sourceId, it.id) }.toSet()
        unified.setArtworkPicks(unified.settings.value.artworkPicks - replaced + picked)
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
