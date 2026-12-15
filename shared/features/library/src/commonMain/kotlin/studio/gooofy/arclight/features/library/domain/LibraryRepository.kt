package studio.gooofy.arclight.features.library.domain

import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemPage
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession

interface LibraryRepository {
    val sessions: StateFlow<List<SourceSession>>

    suspend fun libraries(sourceId: SourceId): List<Library>
    suspend fun items(
        sourceId: SourceId,
        parentId: ItemId,
        startIndex: Int,
        itemTypes: Set<MediaItemType> = emptySet(),
        sort: ItemSort? = null,
        filters: ItemFilters = ItemFilters(),
    ): ItemPage
    suspend fun genres(sourceId: SourceId, parentId: ItemId, itemTypes: Set<MediaItemType>): List<String>
    suspend fun item(sourceId: SourceId, itemId: ItemId): MediaItem
    suspend fun extras(sourceId: SourceId, itemId: ItemId): List<MediaItem>
    suspend fun collectionsContaining(sourceId: SourceId, itemId: ItemId): List<MediaItem>
    suspend fun playlistItems(sourceId: SourceId, playlistId: ItemId): List<MediaItem>
    suspend fun episodes(sourceId: SourceId, seriesId: ItemId, seasonId: ItemId): List<MediaItem>
    suspend fun nextEpisode(sourceId: SourceId, seriesId: ItemId): MediaItem?
    suspend fun setPlayed(sourceId: SourceId, itemId: ItemId, played: Boolean)
    suspend fun continueWatching(sourceId: SourceId): List<MediaItem>
    suspend fun nextUp(sourceId: SourceId): List<MediaItem>
    suspend fun recentlyAdded(sourceId: SourceId, parentId: ItemId): List<MediaItem>
    suspend fun search(sourceId: SourceId, term: String): List<MediaItem>
    fun removeServer(sourceId: SourceId)
}
