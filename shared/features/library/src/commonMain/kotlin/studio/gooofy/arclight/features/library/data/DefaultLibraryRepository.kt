package studio.gooofy.arclight.features.library.data

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemQuery
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.features.library.domain.LibraryRepository

internal class DefaultLibraryRepository(
    private val connectors: SourceConnectors,
    private val sessionStore: SessionStore,
) : LibraryRepository {
    override val sessions = sessionStore.sessions

    override suspend fun libraries(sourceId: SourceId) =
        sessionStore.session(sourceId).let { connectors[it.kind].libraries(it) }

    override suspend fun items(sourceId: SourceId, parentId: ItemId, startIndex: Int) =
        sessionStore.session(sourceId).let { connectors[it.kind].items(it, ItemQuery(parentId, startIndex, PAGE_SIZE)) }

    override fun removeServer(sourceId: SourceId) = sessionStore.remove(sourceId)

    private companion object {
        const val PAGE_SIZE = 100
    }
}
