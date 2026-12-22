package studio.gooofy.arclight.features.library.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemQuery
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.player.LibraryChanges
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.features.library.domain.LibraryRepository

internal class DefaultLibraryRepository(
    private val sources: SourceAccess,
    private val sessionStore: SessionStore,
    private val libraryChanges: LibraryChanges = LibraryChanges(),
) : LibraryRepository {
    private val _reconnected = MutableSharedFlow<SourceId>(extraBufferCapacity = RECONNECTED_BUFFER)
    private val unreachable = MutableStateFlow(emptySet<SourceId>())
    private val titleIndex = mutableMapOf<SourceId, List<MediaItem>>()

    override val sessions = sessionStore.sessions
    override val changes: SharedFlow<ItemId> = libraryChanges.items
    override val reconnected: SharedFlow<SourceId> = _reconnected.asSharedFlow()

    override suspend fun libraries(sourceId: SourceId) = try {
        sources.withSource(sourceId) { libraries(it) }.also { noteReached(sourceId) }
    } catch (e: AppException) {
        unreachable.update { it + sourceId }
        throw e
    }

    override suspend fun items(
        sourceId: SourceId,
        parentId: ItemId,
        startIndex: Int,
        itemTypes: Set<MediaItemType>,
        sort: ItemSort?,
        filters: ItemFilters,
    ) = sources.withSource(sourceId) { items(it, ItemQuery(parentId, startIndex, PAGE_SIZE, itemTypes, sort, filters)) }

    override suspend fun count(sourceId: SourceId, parentId: ItemId, itemTypes: Set<MediaItemType>, filters: ItemFilters) =
        sources.withSource(sourceId) { items(it, ItemQuery(parentId, limit = 0, itemTypes = itemTypes, filters = filters)).totalCount }

    override suspend fun genres(sourceId: SourceId, parentId: ItemId, itemTypes: Set<MediaItemType>) =
        sources.withSource(sourceId) { genres(it, parentId, itemTypes) }

    override suspend fun itemsWithIds(sourceId: SourceId, ids: List<ItemId>) = sources.withSource(sourceId) { session ->
        ids.chunked(PAGE_SIZE).flatMap { items(session, ItemQuery(parentId = null, limit = PAGE_SIZE, ids = it)).items }
    }

    override suspend fun item(sourceId: SourceId, itemId: ItemId) =
        sources.withSource(sourceId) { item(it, itemId) }

    override suspend fun itemsWithProviderIds(sourceId: SourceId, type: MediaItemType, providerIds: Map<String, String>) =
        sources.withSource(sourceId) { itemsWithProviderIds(it, type, providerIds) }

    override suspend fun extras(sourceId: SourceId, itemId: ItemId) =
        sources.withSource(sourceId) { extras(it, itemId) }

    override suspend fun collectionsContaining(sourceId: SourceId, itemId: ItemId) =
        sources.withSource(sourceId) { collectionsContaining(it, itemId) }

    override suspend fun playlistItems(sourceId: SourceId, playlistId: ItemId) =
        sources.withSource(sourceId) { playlistItems(it, playlistId) }

    override suspend fun episodes(sourceId: SourceId, seriesId: ItemId, seasonId: ItemId?) =
        sources.withSource(sourceId) { episodes(it, seriesId, seasonId) }

    override suspend fun similar(sourceId: SourceId, itemId: ItemId) =
        sources.withSource(sourceId) { similar(it, itemId, ROW_SIZE) }

    override suspend fun person(sourceId: SourceId, personId: ItemId) =
        sources.withSource(sourceId) { person(it, personId) }

    override suspend fun personItems(sourceId: SourceId, personId: ItemId) =
        sources.withSource(sourceId) { personItems(it, personId) }

    override suspend fun nextEpisode(sourceId: SourceId, seriesId: ItemId) =
        sources.withSource(sourceId) { nextUp(it, limit = 1, seriesId = seriesId).firstOrNull() }

    override suspend fun setPlayed(sourceId: SourceId, itemId: ItemId, played: Boolean) =
        changing(itemId) { sources.withSource(sourceId) { setPlayed(it, itemId, played) } }

    override suspend fun setFavorite(sourceId: SourceId, itemId: ItemId, favorite: Boolean) =
        changing(itemId) { sources.withSource(sourceId) { setFavorite(it, itemId, favorite) } }

    override suspend fun collections(sourceId: SourceId) =
        sources.withSource(sourceId) { items(it, ItemQuery(parentId = null, limit = PAGE_SIZE, itemTypes = setOf(MediaItemType.Collection), sort = ItemSort())).items }

    override suspend fun favorites(sourceId: SourceId) =
        sources.withSource(sourceId) { items(it, ItemQuery(parentId = null, limit = PAGE_SIZE, itemTypes = FAVORITE_TYPES, sort = ItemSort(), filters = ItemFilters(isFavorite = true))).items }

    override suspend fun addToCollection(sourceId: SourceId, collectionId: ItemId, itemId: ItemId) =
        changing(itemId) { sources.withSource(sourceId) { addToCollection(it, collectionId, itemId) } }

    override suspend fun createCollection(sourceId: SourceId, name: String, itemId: ItemId?) {
        sources.withSource(sourceId) { createCollection(it, name, itemId) }
        itemId?.let { libraryChanges.changed(it) }
    }

    override suspend fun continueWatching(sourceId: SourceId) =
        sources.withSource(sourceId) { continueWatching(it, CONTINUE_WATCHING_SIZE) }

    override suspend fun nextUp(sourceId: SourceId, limit: Int) =
        sources.withSource(sourceId) { nextUp(it, limit) }

    override suspend fun recentlyAdded(sourceId: SourceId, parentId: ItemId) =
        sources.withSource(sourceId) { recentlyAdded(it, ROW_SIZE, parentId) }

    override suspend fun unwatchedPicks(sourceId: SourceId, limit: Int) =
        sources.withSource(sourceId) { unwatchedPicks(it, limit) }

    override suspend fun search(sourceId: SourceId, term: String) =
        sources.withSource(sourceId) { search(it, term, SEARCH_SIZE) }

    override fun cachedTitles(sourceId: SourceId): List<MediaItem> = titleIndex[sourceId].orEmpty()

    override suspend fun titles(sourceId: SourceId): List<MediaItem> =
        sources.withSource(sourceId) { titles(it) }.also { titleIndex[sourceId] = it }

    override suspend fun people(sourceId: SourceId, term: String) =
        sources.withSource(sourceId) { people(it, term, PEOPLE_SIZE) }

    override fun removeServer(sourceId: SourceId) = sessionStore.remove(sourceId)

    private suspend fun changing(itemId: ItemId, change: suspend () -> Unit) {
        change()
        libraryChanges.changed(itemId)
    }

    private fun noteReached(sourceId: SourceId) {
        val wasUnreachable = sourceId in unreachable.getAndUpdate { it - sourceId }
        if (wasUnreachable) _reconnected.tryEmit(sourceId)
    }

    private companion object {
        const val PAGE_SIZE = 100
        const val ROW_SIZE = 20
        const val CONTINUE_WATCHING_SIZE = 50
        const val SEARCH_SIZE = 60
        const val PEOPLE_SIZE = 12
        const val RECONNECTED_BUFFER = 16
        val FAVORITE_TYPES = setOf(MediaItemType.Movie, MediaItemType.Series, MediaItemType.Episode, MediaItemType.Collection)
    }
}
