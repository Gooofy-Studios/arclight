package studio.gooofy.arclight.features.library.domain

import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemPage
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession

interface LibraryRepository {
    val sessions: StateFlow<List<SourceSession>>

    suspend fun libraries(sourceId: SourceId): List<Library>
    suspend fun items(sourceId: SourceId, parentId: ItemId, startIndex: Int): ItemPage
    fun removeServer(sourceId: SourceId)
}
