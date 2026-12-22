package studio.gooofy.arclight.core.player

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import studio.gooofy.arclight.core.model.MediaItemType

data class TitleList(val id: String, val name: String)

data class ListedTitle(val type: MediaItemType, val providerIds: Map<String, String>)

interface TitleLists {
    val changes: Flow<Unit>

    suspend fun lists(): List<TitleList>

    suspend fun titles(listId: String): List<ListedTitle>

    object None : TitleLists {
        override val changes: Flow<Unit> = emptyFlow()

        override suspend fun lists(): List<TitleList> = emptyList()

        override suspend fun titles(listId: String): List<ListedTitle> = emptyList()
    }
}
