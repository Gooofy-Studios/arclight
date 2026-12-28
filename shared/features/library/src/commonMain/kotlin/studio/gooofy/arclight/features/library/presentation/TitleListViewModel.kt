package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.player.TitleLists
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.ListMatch
import studio.gooofy.arclight.features.library.domain.ListedTitles
import studio.gooofy.arclight.features.library.domain.refreshes

data class TitleListState(
    val items: List<MediaItem> = emptyList(),
    val match: ListMatch? = null,
    val isLoading: Boolean = true,
    val error: AppError? = null,
) {
    val isEmpty: Boolean get() = items.isEmpty() && !isLoading && error == null
    val countLabel: String? get() = match?.label
    val emptyTitle: String get() = "Nothing to show"
    val emptyMessage: String get() = "None of the titles in this list are on your servers."
}

class TitleListViewModel(
    private val listId: String,
    private val repository: LibraryRepository,
    private val listed: ListedTitles,
    lists: TitleLists,
) : ViewModel() {
    private val _state = MutableStateFlow(TitleListState())

    val state: StateFlow<TitleListState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            merge(repository.refreshes, lists.changes).onStart { emit(Unit) }.collectLatest { load() }
        }
    }

    private suspend fun load() {
        try {
            val items = listed.items(listId)
            val match = listed.match(listId)
            _state.update { TitleListState(items, match, isLoading = false) }
        } catch (e: AppException) {
            _state.update { it.copy(isLoading = false, error = e.error.takeIf { _ -> it.items.isEmpty() }) }
        }
    }
}
