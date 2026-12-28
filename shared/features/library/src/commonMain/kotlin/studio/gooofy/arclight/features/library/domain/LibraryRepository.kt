package studio.gooofy.arclight.features.library.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.ArtworkOption
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemPage
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.model.PersonProfile
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession

interface LibraryRepository {
    val sessions: StateFlow<List<SourceSession>>
    val changes: SharedFlow<ItemId>
    val reconnected: SharedFlow<SourceId>
    val artworkServerChanges: Flow<Unit>

    suspend fun libraries(sourceId: SourceId): List<Library>
    suspend fun items(
        sourceId: SourceId,
        parentId: ItemId,
        startIndex: Int,
        itemTypes: Set<MediaItemType> = emptySet(),
        sort: ItemSort? = null,
        filters: ItemFilters = ItemFilters(),
    ): ItemPage
    suspend fun count(sourceId: SourceId, parentId: ItemId, itemTypes: Set<MediaItemType>, filters: ItemFilters): Int
    suspend fun genres(sourceId: SourceId, parentId: ItemId, itemTypes: Set<MediaItemType>): List<String>
    suspend fun itemsWithIds(sourceId: SourceId, ids: List<ItemId>): List<MediaItem>
    suspend fun item(sourceId: SourceId, itemId: ItemId): MediaItem
    suspend fun itemsWithProviderIds(sourceId: SourceId, type: MediaItemType, providerIds: Map<String, String>): List<MediaItem>
    suspend fun extras(sourceId: SourceId, itemId: ItemId): List<MediaItem>
    suspend fun collectionsContaining(sourceId: SourceId, itemId: ItemId): List<MediaItem>
    suspend fun playlistItems(sourceId: SourceId, playlistId: ItemId): List<MediaItem>
    suspend fun episodes(sourceId: SourceId, seriesId: ItemId, seasonId: ItemId?): List<MediaItem>
    suspend fun similar(sourceId: SourceId, itemId: ItemId): List<MediaItem>
    suspend fun person(sourceId: SourceId, personId: ItemId): PersonProfile
    suspend fun personItems(sourceId: SourceId, personId: ItemId): List<MediaItem>
    suspend fun nextEpisode(sourceId: SourceId, seriesId: ItemId): MediaItem?
    suspend fun setPlayed(sourceId: SourceId, itemId: ItemId, played: Boolean)
    suspend fun setFavorite(sourceId: SourceId, itemId: ItemId, favorite: Boolean)
    suspend fun collections(sourceId: SourceId): List<MediaItem>
    suspend fun favorites(sourceId: SourceId): List<MediaItem>
    suspend fun addToCollection(sourceId: SourceId, collectionId: ItemId, itemId: ItemId)
    suspend fun createCollection(sourceId: SourceId, name: String, itemId: ItemId?)
    suspend fun canChangeArtwork(sourceId: SourceId): Boolean
    suspend fun artworkOptions(sourceId: SourceId, itemId: ItemId, kind: ArtworkKind): List<ArtworkOption>
    suspend fun setArtwork(copies: List<MediaItem>, targets: Set<SourceId>, kind: ArtworkKind, option: ArtworkOption): Set<SourceId>
    suspend fun continueWatching(sourceId: SourceId): List<MediaItem>
    suspend fun nextUp(sourceId: SourceId, limit: Int): List<MediaItem>
    suspend fun recentlyAdded(sourceId: SourceId, parentId: ItemId): List<MediaItem>
    suspend fun unwatchedPicks(sourceId: SourceId, limit: Int): List<MediaItem>
    suspend fun search(sourceId: SourceId, term: String): List<MediaItem>
    fun cachedTitles(sourceId: SourceId): List<MediaItem>
    suspend fun titles(sourceId: SourceId): List<MediaItem>
    suspend fun people(sourceId: SourceId, term: String): List<Person>
    fun removeServer(sourceId: SourceId)
}

suspend fun LibraryRepository.playTarget(item: MediaItem): MediaItem? =
    if (item.type == MediaItemType.Series) seriesPlayTarget(item) else item

private suspend fun LibraryRepository.seriesPlayTarget(series: MediaItem): MediaItem? =
    nextEpisode(series.sourceId, series.id) ?: episodes(series.sourceId, series.id, seasonId = null).firstOrNull()

internal val LibraryRepository.refreshes: Flow<Unit> get() = merge(changes.map {}, artworkServerChanges)
