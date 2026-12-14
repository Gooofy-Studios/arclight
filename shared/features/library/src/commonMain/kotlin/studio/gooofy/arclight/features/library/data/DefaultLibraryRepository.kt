package studio.gooofy.arclight.features.library.data

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemQuery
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

    override suspend fun items(sourceId: SourceId, parentId: ItemId, startIndex: Int) =
        sources.withSource(sourceId) { items(it, ItemQuery(parentId, startIndex, PAGE_SIZE)) }

    override suspend fun continueWatching(sourceId: SourceId) =
        sources.withSource(sourceId) { continueWatching(it, ROW_SIZE) }

    override suspend fun nextUp(sourceId: SourceId) =
        sources.withSource(sourceId) { nextUp(it, ROW_SIZE) }

    override suspend fun recentlyAdded(sourceId: SourceId) =
        sources.withSource(sourceId) { recentlyAdded(it, ROW_SIZE) }

    override suspend fun search(sourceId: SourceId, term: String) =
        sources.withSource(sourceId) { search(it, term, SEARCH_SIZE) }

    override fun removeServer(sourceId: SourceId) = sessionStore.remove(sourceId)

    private companion object {
        const val PAGE_SIZE = 100
        const val ROW_SIZE = 20
        const val SEARCH_SIZE = 60
    }
}
