package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.refreshes

sealed interface CollectionState {
    data object Loading : CollectionState
    data class Failed(val error: AppError) : CollectionState
    data class Ready(val collection: MediaItem, val items: List<MediaItem>) : CollectionState {
        val next: MediaItem? get() = items.firstOrNull { !it.userData.played && it.isPlayable } ?: items.firstOrNull { it.isPlayable }
        val playLabel: String? get() = next?.let { if (items.any { item -> item.userData.played || item.progressFraction != null }) "Play next: ${it.title}" else "Play ${it.title}" }
        val backdropUrl: String? get() = collection.backdropUrl ?: next?.backdropUrl
        val collagePosters: List<String> get() = items.mapNotNull { it.posterUrl }.take(COLLAGE_SIZE)
        val facts: List<String>
            get() {
                val watched = items.count { it.userData.played }
                val runtime = items.sumOf { it.runtimeSeconds ?: 0.0 }
                return listOfNotNull(
                    CountNoun.of(items).label(items.size),
                    "$watched watched".takeIf { watched > 0 },
                    durationLabel(runtime).takeIf { runtime > 0 },
                )
            }
    }
}

sealed interface CollectionAction {
    data object Refresh : CollectionAction
}

class CollectionViewModel(
    private val sourceId: SourceId,
    private val collectionId: ItemId,
    private val repository: LibraryRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<CollectionState>(CollectionState.Loading)

    val state: StateFlow<CollectionState> = _state.asStateFlow()

    init {
        load()
        viewModelScope.launch { repository.refreshes.collect { load() } }
    }

    fun onAction(action: CollectionAction) {
        when (action) {
            CollectionAction.Refresh -> load()
        }
    }

    private fun load() {
        viewModelScope.launch {
            _state.value = try {
                fetch()
            } catch (e: AppException) {
                (_state.value as? CollectionState.Ready) ?: CollectionState.Failed(e.error)
            }
        }
    }

    private suspend fun fetch() = coroutineScope {
        val collection = async { repository.item(sourceId, collectionId) }
        val items = repository.items(sourceId, collectionId, 0, sort = RELEASE_ORDER).items
        CollectionState.Ready(collection.await(), items)
    }

    private companion object {
        val RELEASE_ORDER = ItemSort(SortField.ReleaseDate, descending = false)
    }
}

private const val COLLAGE_SIZE = 3
