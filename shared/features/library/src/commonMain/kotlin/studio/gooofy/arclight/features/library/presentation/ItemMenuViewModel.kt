package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.features.library.domain.HiddenItem
import studio.gooofy.arclight.features.library.domain.HomeLayoutRepository
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import kotlin.time.Duration.Companion.seconds

enum class ItemMenuEntry { Play, MarkWatched, MarkUnwatched, AddToCollection, AddToFavorites, RemoveFromFavorites, ShowDetails, RemoveFromRow }

data class ItemMenu(val item: MediaItem, val row: HomeRow? = null) {
    val entries: List<ItemMenuEntry>
        get() = listOfNotNull(
            ItemMenuEntry.Play.takeIf { item.isPlayable },
            (if (item.userData.played) ItemMenuEntry.MarkUnwatched else ItemMenuEntry.MarkWatched).takeIf { item.type in WATCHABLE },
            ItemMenuEntry.AddToCollection.takeIf { item.type == MediaItemType.Movie },
            if (item.userData.isFavorite) ItemMenuEntry.RemoveFromFavorites else ItemMenuEntry.AddToFavorites,
            ItemMenuEntry.ShowDetails.takeIf { item.type in WATCHABLE },
            ItemMenuEntry.RemoveFromRow.takeIf { row?.isCustom == true },
        )

    fun label(entry: ItemMenuEntry): String = when (entry) {
        ItemMenuEntry.Play -> "Play"
        ItemMenuEntry.MarkWatched -> "Mark as watched"
        ItemMenuEntry.MarkUnwatched -> "Mark as unwatched"
        ItemMenuEntry.AddToCollection -> "Add to collection"
        ItemMenuEntry.AddToFavorites -> "Add to favorites"
        ItemMenuEntry.RemoveFromFavorites -> "Remove from favorites"
        ItemMenuEntry.ShowDetails -> "Show details"
        ItemMenuEntry.RemoveFromRow -> "Remove from ${row?.title.orEmpty()}"
    }

    private companion object {
        val WATCHABLE = setOf(MediaItemType.Movie, MediaItemType.Episode, MediaItemType.Series, MediaItemType.Video)
    }
}

data class CollectionPicker(val item: MediaItem, val collections: List<MediaItem> = emptyList(), val isLoading: Boolean = true)

data class ItemNotice(val text: String, val canUndo: Boolean = false)

data class ItemMenuState(val picker: CollectionPicker? = null, val notice: ItemNotice? = null)

sealed interface ItemMenuAction {
    data class Select(val menu: ItemMenu, val entry: ItemMenuEntry) : ItemMenuAction
    data class PickCollection(val collection: MediaItem) : ItemMenuAction
    data class CreateCollection(val name: String) : ItemMenuAction
    data object ClosePicker : ItemMenuAction
    data object Undo : ItemMenuAction
    data object DismissNotice : ItemMenuAction
}

class ItemMenuViewModel(
    private val repository: LibraryRepository,
    private val layout: HomeLayoutRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ItemMenuState())
    private var undo: (suspend () -> Unit)? = null
    private var noticeTimer: Job? = null

    val state: StateFlow<ItemMenuState> = _state.asStateFlow()

    fun onAction(action: ItemMenuAction) {
        when (action) {
            is ItemMenuAction.Select -> select(action.menu, action.entry)
            is ItemMenuAction.PickCollection -> addToCollection(action.collection)
            is ItemMenuAction.CreateCollection -> createCollection(action.name.trim())
            ItemMenuAction.ClosePicker -> _state.update { it.copy(picker = null) }
            ItemMenuAction.Undo -> undoLast()
            ItemMenuAction.DismissNotice -> dismissNotice()
        }
    }

    private fun select(menu: ItemMenu, entry: ItemMenuEntry) {
        val item = menu.item
        when (entry) {
            ItemMenuEntry.MarkWatched, ItemMenuEntry.MarkUnwatched -> setPlayed(item, entry == ItemMenuEntry.MarkWatched)
            ItemMenuEntry.AddToFavorites, ItemMenuEntry.RemoveFromFavorites -> setFavorite(item, entry == ItemMenuEntry.AddToFavorites)
            ItemMenuEntry.AddToCollection -> openPicker(item)
            ItemMenuEntry.RemoveFromRow -> menu.row?.let { hide(HiddenItem(it, item.sourceId.value, item.id.value), it) }
            ItemMenuEntry.Play, ItemMenuEntry.ShowDetails -> Unit
        }
    }

    private fun setPlayed(item: MediaItem, played: Boolean) = change(
        notice = if (played) "Marked as watched" else "Marked as unwatched",
        apply = { repository.setPlayed(item.sourceId, item.id, played) },
        revert = { repository.setPlayed(item.sourceId, item.id, !played) },
    )

    private fun setFavorite(item: MediaItem, favorite: Boolean) = change(
        notice = if (favorite) "Added to favorites" else "Removed from favorites",
        apply = { repository.setFavorite(item.sourceId, item.id, favorite) },
        revert = { repository.setFavorite(item.sourceId, item.id, !favorite) },
    )

    private fun hide(hidden: HiddenItem, row: HomeRow) = change(
        notice = "Removed from ${row.title}",
        apply = { layout.setHidden(hidden, isHidden = true) },
        revert = { layout.setHidden(hidden, isHidden = false) },
    )

    private fun change(notice: String, apply: suspend () -> Unit, revert: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                apply()
                undo = revert
                show(ItemNotice(notice, canUndo = true))
            } catch (e: AppException) {
                show(ItemNotice(e.error.userMessage))
            }
        }
    }

    private fun openPicker(item: MediaItem) {
        _state.update { it.copy(picker = CollectionPicker(item)) }
        viewModelScope.launch {
            val collections = try {
                repository.collections(item.sourceId).sortedBy { it.title.lowercase() }
            } catch (_: AppException) {
                emptyList()
            }
            _state.update { state -> state.copy(picker = state.picker?.takeIf { it.item == item }?.copy(collections = collections, isLoading = false)) }
        }
    }

    private fun addToCollection(collection: MediaItem) {
        val item = _state.value.picker?.item ?: return
        finishPicker("Added to ${collection.title}") { repository.addToCollection(item.sourceId, collection.id, item.id) }
    }

    private fun createCollection(name: String) {
        val item = _state.value.picker?.item ?: return
        if (name.isEmpty()) return
        finishPicker("Added to $name") { repository.createCollection(item.sourceId, name, item.id) }
    }

    private fun finishPicker(notice: String, apply: suspend () -> Unit) {
        _state.update { it.copy(picker = null) }
        viewModelScope.launch {
            try {
                apply()
                undo = null
                show(ItemNotice(notice))
            } catch (e: AppException) {
                show(ItemNotice(e.error.userMessage))
            }
        }
    }

    private fun undoLast() {
        val revert = undo ?: return
        undo = null
        dismissNotice()
        viewModelScope.launch {
            try {
                revert()
            } catch (e: AppException) {
                show(ItemNotice(e.error.userMessage))
            }
        }
    }

    private fun show(notice: ItemNotice) {
        noticeTimer?.cancel()
        _state.update { it.copy(notice = notice) }
        noticeTimer = viewModelScope.launch {
            delay(NOTICE_DURATION)
            _state.update { it.copy(notice = null) }
        }
    }

    private fun dismissNotice() {
        noticeTimer?.cancel()
        _state.update { it.copy(notice = null) }
    }

    private companion object {
        val NOTICE_DURATION = 4.seconds
    }
}
