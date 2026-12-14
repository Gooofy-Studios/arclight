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
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.MergedPager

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

class BrowseViewModel(target: BrowseTarget, repository: LibraryRepository) : ViewModel() {
    private val _state = MutableStateFlow(BrowseState())
    private val pager = MergedPager(target.sources) { source, startIndex ->
        repository.items(source.sourceId, source.parentId, startIndex, target.itemTypes)
    }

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
                val items = pager.next()
                _state.update { it.copy(items = it.items + items, totalCount = pager.totalCount, isLoading = false) }
            } catch (e: AppException) {
                _state.update { it.copy(isLoading = false, error = e.error) }
            }
        }
    }
}
