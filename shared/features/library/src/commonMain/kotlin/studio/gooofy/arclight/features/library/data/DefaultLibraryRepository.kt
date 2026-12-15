package studio.gooofy.arclight.features.library.data

import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemQuery
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.features.library.domain.LibraryRepository

internal class DefaultLibraryRepository(
    private val sources: SourceAccess,
    private val sessionStore: SessionStore,
) : LibraryRepository {
    override val sessions = sessionStore.sessions

    override suspend fun libraries(sourceId: SourceId) =
        sources.withSource(sourceId) { libraries(it) }

    override suspend fun items(
        sourceId: SourceId,
        parentId: ItemId,
        startIndex: Int,
        itemTypes: Set<MediaItemType>,
        sort: ItemSort?,
        filters: ItemFilters,
    ) = sources.withSource(sourceId) { items(it, ItemQuery(parentId, startIndex, PAGE_SIZE, itemTypes, sort, filters)) }

    override suspend fun genres(sourceId: SourceId, parentId: ItemId, itemTypes: Set<MediaItemType>) =
        sources.withSource(sourceId) { genres(it, parentId, itemTypes) }

    override suspend fun item(sourceId: SourceId, itemId: ItemId) =
        sources.withSource(sourceId) { item(it, itemId) }

    override suspend fun extras(sourceId: SourceId, itemId: ItemId) =
        sources.withSource(sourceId) { extras(it, itemId) }

    override suspend fun collectionsContaining(sourceId: SourceId, itemId: ItemId) =
        sources.withSource(sourceId) { collectionsContaining(it, itemId) }

    override suspend fun playlistItems(sourceId: SourceId, playlistId: ItemId) =
        sources.withSource(sourceId) { playlistItems(it, playlistId) }

    override suspend fun episodes(sourceId: SourceId, seriesId: ItemId, seasonId: ItemId) =
        sources.withSource(sourceId) { episodes(it, seriesId, seasonId) }

    override suspend fun nextEpisode(sourceId: SourceId, seriesId: ItemId) =
        sources.withSource(sourceId) { nextUp(it, limit = 1, seriesId = seriesId).firstOrNull() }

    override suspend fun setPlayed(sourceId: SourceId, itemId: ItemId, played: Boolean) =
        sources.withSource(sourceId) { setPlayed(it, itemId, played) }

    override suspend fun continueWatching(sourceId: SourceId) =
        sources.withSource(sourceId) { continueWatching(it, CONTINUE_WATCHING_SIZE) }

    override suspend fun nextUp(sourceId: SourceId) =
        sources.withSource(sourceId) { nextUp(it, ROW_SIZE) }

    override suspend fun recentlyAdded(sourceId: SourceId, parentId: ItemId) =
        sources.withSource(sourceId) { recentlyAdded(it, ROW_SIZE, parentId) }

    override suspend fun search(sourceId: SourceId, term: String) =
        sources.withSource(sourceId) { search(it, term, SEARCH_SIZE) }

    override fun removeServer(sourceId: SourceId) = sessionStore.remove(sourceId)

    private companion object {
        const val PAGE_SIZE = 100
        const val ROW_SIZE = 20
        const val CONTINUE_WATCHING_SIZE = 50
        const val SEARCH_SIZE = 60
    }
}
