package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.features.library.domain.LibraryRepository

data class BrowseState(
    val items: List<MediaItem> = emptyList(),
    val totalCount: Int? = null,
    val isLoading: Boolean = false,
    val error: AppError? = null,
) {
    val canLoadMore: Boolean get() = !isLoading && error == null && totalCount?.let { items.size < it } ?: true
}

sealed interface BrowseAction {
    data object LoadMore : BrowseAction
    data object Retry : BrowseAction
}

class BrowseViewModel(
    val sourceId: SourceId,
    private val parentId: ItemId,
    private val repository: LibraryRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(BrowseState())

    val state: StateFlow<BrowseState> = _state.asStateFlow()

    init {
        loadMore()
    }

    fun onAction(action: BrowseAction) {
        when (action) {
            BrowseAction.LoadMore -> if (_state.value.canLoadMore) loadMore()
            BrowseAction.Retry -> {
                _state.update { it.copy(error = null) }
                loadMore()
            }
        }
    }

    private fun loadMore() {
        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            try {
                val page = repository.items(sourceId, parentId, _state.value.items.size)
                _state.update { it.copy(items = it.items + page.items, totalCount = page.totalCount, isLoading = false) }
            } catch (e: AppException) {
                _state.update { it.copy(isLoading = false, error = e.error) }
            }
        }
    }
}
