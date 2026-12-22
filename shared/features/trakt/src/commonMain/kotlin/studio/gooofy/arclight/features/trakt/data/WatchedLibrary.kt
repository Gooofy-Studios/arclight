package studio.gooofy.arclight.features.trakt.data

import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemQuery
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.WatchState
import studio.gooofy.arclight.core.model.providerKeys
import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.features.trakt.domain.LocalWatch
import studio.gooofy.arclight.features.trakt.domain.RemoteWatch
import studio.gooofy.arclight.features.trakt.domain.localWatch
import kotlin.time.Instant

class WatchedLibrary private constructor(
    private val sources: SourceAccess,
    private val sourceId: SourceId,
    titles: List<MediaItem>,
    private val played: List<MediaItem>,
) {
    private val titlesByKey = titles.flatMap { item -> providerKeys(item.type, item.providerIds).map { it to item } }.toMap()
    private val titlesById = titles.associateBy { it.id }

    val watches: List<LocalWatch> get() = played.mapNotNull { it.localWatch(seriesProviderIds(it)) }

    suspend fun markWatched(watches: List<RemoteWatch>): Int {
        val playedKeys = this.watches.flatMapTo(mutableSetOf()) { it.keys }
        val missing = watches.filter { watch -> watch.keys.none(playedKeys::contains) }
        val (movies, episodes) = missing.partition { it.type == MediaItemType.Movie }
        return movies.count { markMovie(it) } + episodes.groupBy { it.traktId }.values.sumOf { markEpisodes(it) }
    }

    private suspend fun markMovie(watch: RemoteWatch): Boolean {
        val movie = title(watch) ?: return false
        markPlayed(movie.id, watch)
        return true
    }

    private suspend fun markEpisodes(watches: List<RemoteWatch>): Int {
        val series = title(watches.first()) ?: return 0
        val byNumber = watches.associateBy { it.season to it.episode }
        return sources.withSource(sourceId) { episodes(it, series.id, seasonId = null) }
            .filterNot { it.userData.played }
            .mapNotNull { episode -> byNumber[episode.seasonNumber to episode.episodeNumber]?.let { episode.id to it } }
            .onEach { (id, watch) -> markPlayed(id, watch) }
            .size
    }

    private suspend fun markPlayed(id: ItemId, watch: RemoteWatch) = sources.withSource(sourceId) { setPlayed(it, id, played = true, watch.at.takeIf { at -> at > UNKNOWN }) }

    private fun title(watch: RemoteWatch): MediaItem? = watch.titleKeys.firstNotNullOfOrNull(titlesByKey::get)

    private fun seriesProviderIds(item: MediaItem): Map<String, String> = item.details.seriesId?.let(titlesById::get)?.providerIds.orEmpty()

    companion object {
        private const val PAGE_SIZE = 500
        private val UNKNOWN = Instant.fromEpochSeconds(0)
        private val WATCHED = ItemFilters(watchState = WatchState.Watched)
        private val PLAYED_TYPES = setOf(MediaItemType.Movie, MediaItemType.Episode)

        suspend fun load(sources: SourceAccess, sourceId: SourceId): WatchedLibrary =
            WatchedLibrary(sources, sourceId, sources.withSource(sourceId) { titles(it) }, played(sources, sourceId))

        private suspend fun played(sources: SourceAccess, sourceId: SourceId): List<MediaItem> {
            val items = mutableListOf<MediaItem>()
            do {
                val query = ItemQuery(parentId = null, startIndex = items.size, limit = PAGE_SIZE, itemTypes = PLAYED_TYPES, filters = WATCHED)
                val page = sources.withSource(sourceId) { items(it, query) }
                items += page.items
            } while (page.items.isNotEmpty() && items.size < page.totalCount)
            return items
        }
    }
}
