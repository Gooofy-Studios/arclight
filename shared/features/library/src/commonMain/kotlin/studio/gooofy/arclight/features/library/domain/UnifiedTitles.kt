package studio.gooofy.arclight.features.library.domain

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.allCopies
import studio.gooofy.arclight.core.model.showKeys
import studio.gooofy.arclight.core.model.titleKeys

class UnifiedTitles(
    private val repository: LibraryRepository,
    private val unified: UnifiedLibraryRepository,
) {
    private val seriesProviderIds = mutableMapOf<SeriesRef, Map<String, String>>()

    val mergesTitles: Boolean get() = unified.settings.value.mergesTitles

    suspend fun merge(items: List<MediaItem>, onePerShow: Boolean = false): List<MediaItem> {
        if (!mergesTitles) return items
        resolveSeries(items.flatMap { it.allCopies }.mapNotNull { it.seriesRef })
        val merged = mergeKnown(items)
        return if (onePerShow) merged.onePerShow() else merged
    }

    fun mergeKnown(items: List<MediaItem>): List<MediaItem> =
        if (mergesTitles) mergeCopies(items) { titleKeys(it, knownSeriesIds(it.seriesRef)) } else items

    suspend fun seriesIds(episode: MediaItem): Map<String, String> {
        val ref = episode.seriesRef ?: return emptyMap()
        resolveSeries(listOf(ref))
        return knownSeriesIds(ref)
    }

    private fun List<MediaItem>.onePerShow(): List<MediaItem> {
        val shows = mutableMapOf<String, SourceId>()
        return filter { item ->
            val keys = showKeys(knownSeriesIds(item.seriesRef))
            val continuesOtherServer = keys.any { key -> shows[key]?.let { it != item.sourceId } == true }
            keys.forEach { shows.getOrPut(it) { item.sourceId } }
            !continuesOtherServer
        }
    }

    private fun knownSeriesIds(ref: SeriesRef?): Map<String, String> {
        ref ?: return emptyMap()
        return seriesProviderIds[ref] ?: repository.cachedTitles(ref.sourceId).firstOrNull { it.id == ref.seriesId }?.providerIds.orEmpty()
    }

    private suspend fun resolveSeries(refs: List<SeriesRef>) {
        val missing = refs.distinct().filter { knownSeriesIds(it).isEmpty() && it !in seriesProviderIds }
        if (missing.isEmpty()) return
        val resolved = coroutineScope { missing.map { ref -> async { ref to providerIdsOf(ref) } }.awaitAll() }
        seriesProviderIds.putAll(resolved)
    }

    private suspend fun providerIdsOf(ref: SeriesRef): Map<String, String> = try {
        repository.item(ref.sourceId, ref.seriesId).providerIds
    } catch (_: AppException) {
        emptyMap()
    }

    private val MediaItem.seriesRef: SeriesRef?
        get() = details.seriesId?.takeIf { type == MediaItemType.Episode }?.let { SeriesRef(sourceId, it) }

    private data class SeriesRef(val sourceId: SourceId, val seriesId: ItemId)
}
