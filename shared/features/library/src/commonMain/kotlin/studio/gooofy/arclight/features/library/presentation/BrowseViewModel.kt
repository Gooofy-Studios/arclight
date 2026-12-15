package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.features.library.domain.BrowseSource
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.LibrarySorts
import studio.gooofy.arclight.features.library.domain.MergedPager
import studio.gooofy.arclight.features.library.domain.order

enum class BrowseMode { Titles, Collections }

data class BrowseState(
    val items: List<MediaItem> = emptyList(),
    val totalCount: Int? = null,
    val isLoading: Boolean = false,
    val error: AppError? = null,
    val isFilterable: Boolean = false,
    val sort: ItemSort = ItemSort(),
    val filters: ItemFilters = ItemFilters(),
    val filterChips: List<FilterChip> = emptyList(),
    val modes: List<BrowseMode> = emptyList(),
    val mode: BrowseMode = BrowseMode.Titles,
) {
    val canLoadMore: Boolean get() = !isLoading && error == null && totalCount?.let { items.size < it } ?: true
    val sortFields: List<SortField> get() = SortField.entries
    val sortDirections: List<ItemSort> get() = listOf(false, true).map { sort.copy(descending = it) }.sortedBy { it.descending != sort.field.startsDescending }
}

sealed interface BrowseAction {
    data object LoadMore : BrowseAction
    data object Retry : BrowseAction
    data class SelectSort(val sort: ItemSort) : BrowseAction
    data class SelectFilter(val kind: FilterKind, val index: Int?) : BrowseAction
    data object ClearFilters : BrowseAction
    data class SelectMode(val mode: BrowseMode) : BrowseAction
}

class BrowseViewModel(
    private val target: BrowseTarget,
    private val repository: LibraryRepository,
    private val sorts: LibrarySorts,
) : ViewModel() {
    private val isFilterable: Boolean get() = target.itemTypes.isNotEmpty() && _state.value.mode == BrowseMode.Titles
    private val activeTarget: BrowseTarget get() = if (_state.value.mode == BrowseMode.Collections) target.collections else target
    private var choices = FilterChoices(emptyList(), includesMediaFilters)
    private val _state = MutableStateFlow(BrowseState())
    private lateinit var pager: MergedPager
    private var load: Job? = null

    val state: StateFlow<BrowseState> = _state.asStateFlow()

    init {
        _state.value = initialState()
        pager = pager()
        loadMore()
        if (isFilterable) loadGenres()
        if (target.offersCollections) loadCollectionsMode()
    }

    fun onAction(action: BrowseAction) {
        when (action) {
            BrowseAction.LoadMore -> if (_state.value.canLoadMore) loadMore()
            BrowseAction.Retry -> {
                _state.update { it.copy(error = null) }
                loadMore()
            }
            is BrowseAction.SelectSort -> selectSort(action.sort)
            is BrowseAction.SelectFilter -> applyFilters(choices.select(_state.value.filters, action.kind, action.index))
            BrowseAction.ClearFilters -> applyFilters(ItemFilters())
            is BrowseAction.SelectMode -> if (action.mode != _state.value.mode) restart { it.copy(mode = action.mode) }
        }
    }

    private fun initialState(): BrowseState {
        val sort = if (isFilterable) sorts.sort(target) else ItemSort()
        return BrowseState(isFilterable = isFilterable, sort = sort, filterChips = choices.chips(ItemFilters()))
    }

    private fun selectSort(sort: ItemSort) {
        if (sort == _state.value.sort) return
        sorts.setSort(target, sort)
        restart { it.copy(sort = sort) }
    }

    private fun applyFilters(filters: ItemFilters) {
        restart { it.copy(filters = filters, filterChips = choices.chips(filters)) }
    }

    private fun restart(change: (BrowseState) -> BrowseState) {
        load?.cancel()
        _state.update { change(it).copy(items = emptyList(), totalCount = null, error = null) }
        _state.update { it.copy(isFilterable = isFilterable) }
        pager = pager()
        loadMore()
    }

    private fun pager(): MergedPager {
        val active = activeTarget
        val filters = if (isFilterable) _state.value.filters else ItemFilters()
        val sort = if (isFilterable) _state.value.sort else active.defaultSort
        return MergedPager(active.sources, (sort ?: ItemSort()).order) { source, startIndex ->
            repository.items(source.sourceId, source.parentId, startIndex, active.itemTypes, sort, filters)
        }
    }

    private fun loadCollectionsMode() {
        viewModelScope.launch {
            val collections = target.collections
            val hasCollections = collections.sources.any { source ->
                try {
                    repository.items(source.sourceId, source.parentId, 0, collections.itemTypes, collections.defaultSort).totalCount > 0
                } catch (e: AppException) {
                    false
                }
            }
            if (hasCollections) _state.update { it.copy(modes = BrowseMode.entries) }
        }
    }

    private fun loadMore() {
        _state.update { it.copy(isLoading = true) }
        val current = pager
        load = viewModelScope.launch {
            try {
                val items = current.next()
                _state.update { it.copy(items = it.items + items, totalCount = current.totalCount, isLoading = false) }
            } catch (e: AppException) {
                _state.update { it.copy(isLoading = false, error = e.error) }
            }
        }
    }

    private fun loadGenres() {
        viewModelScope.launch {
            val genres = target.sources
                .map { source -> async { genres(source) } }
                .awaitAll()
                .flatten()
                .distinctBy { it.lowercase() }
                .sortedBy { it.lowercase() }
            choices = FilterChoices(genres, includesMediaFilters)
            _state.update { it.copy(filterChips = choices.chips(it.filters)) }
        }
    }

    private suspend fun genres(source: BrowseSource): List<String> = try {
        repository.genres(source.sourceId, source.parentId, target.itemTypes)
    } catch (e: AppException) {
        emptyList()
    }

    private val includesMediaFilters: Boolean
        get() = target.itemTypes.any { it != MediaItemType.Series }
}
