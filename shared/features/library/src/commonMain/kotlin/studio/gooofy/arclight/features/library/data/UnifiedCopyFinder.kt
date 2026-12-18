package studio.gooofy.arclight.features.library.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.player.TitleCopyFinder
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.UnifiedLibraryRepository
import studio.gooofy.arclight.features.library.domain.UnifiedTitles
import studio.gooofy.arclight.features.library.domain.matchedProviderIds

class UnifiedCopyFinder(
    private val repository: LibraryRepository,
    private val unified: UnifiedLibraryRepository,
    private val titles: UnifiedTitles,
) : TitleCopyFinder {
    override val picksBestVersion: Boolean
        get() = unified.settings.value.let { it.mergesTitles && it.picksBestVersion }

    override suspend fun copiesOf(item: MediaItem): List<MediaItem> {
        if (!titles.mergesTitles) return emptyList()
        if (item.copies.isNotEmpty()) return item.copies
        val others = repository.sessions.value.map { it.sourceId }.filter { it != item.sourceId }
        if (others.isEmpty()) return emptyList()
        return coroutineScope { others.map { async { copyOn(it, item) } }.awaitAll().filterNotNull() }
    }

    private suspend fun copyOn(sourceId: SourceId, item: MediaItem): MediaItem? = try {
        when (item.type) {
            MediaItemType.Movie -> titleOn(sourceId, item.type, item.providerIds)?.let { withAllVersions(it) }
            MediaItemType.Series -> titleOn(sourceId, item.type, item.providerIds)
            MediaItemType.Episode -> episodeOn(sourceId, item)?.let { withAllVersions(it) }
            else -> null
        }
    } catch (_: AppException) {
        null
    }

    private suspend fun withAllVersions(copy: MediaItem): MediaItem = repository.item(copy.sourceId, copy.id)

    private suspend fun titleOn(sourceId: SourceId, type: MediaItemType, providerIds: Map<String, String>): MediaItem? {
        val matched = matchedProviderIds(providerIds).takeIf { it.isNotEmpty() } ?: return null
        return repository.itemsWithProviderIds(sourceId, type, matched).firstOrNull()
    }

    private suspend fun episodeOn(sourceId: SourceId, episode: MediaItem): MediaItem? {
        val season = episode.seasonNumber ?: return null
        val number = episode.episodeNumber ?: return null
        val series = titleOn(sourceId, MediaItemType.Series, titles.seriesIds(episode)) ?: return null
        return repository.episodes(sourceId, series.id, seasonId = null).firstOrNull { it.seasonNumber == season && it.episodeNumber == number }
    }
}
