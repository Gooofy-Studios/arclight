package studio.gooofy.arclight.core.player

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import studio.gooofy.arclight.core.model.ItemId

class LibraryChanges {
    private val _items = MutableSharedFlow<ItemId>(extraBufferCapacity = BUFFER)

    val items: SharedFlow<ItemId> = _items.asSharedFlow()

    suspend fun changed(itemId: ItemId) = _items.emit(itemId)

    private companion object {
        const val BUFFER = 16
    }
}
