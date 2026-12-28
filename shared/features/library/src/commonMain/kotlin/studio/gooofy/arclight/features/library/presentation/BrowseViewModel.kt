package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.features.library.domain.BrowseSource
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.LibrarySorts
import studio.gooofy.arclight.features.library.domain.MergedPager
import studio.gooofy.arclight.features.library.domain.UnifiedTitles
import studio.gooofy.arclight.features.library.domain.order

data class FilterSheet(
    val filters: ItemFilters,
    val groups: List<FilterGroup>,
    val matchCount: Int? = null,
    val noun: CountNoun = CountNoun.Item,
) {
    val canReset: Boolean get() = !filters.isEmpty
    val showLabel: String get() = matchCount?.let { "Show ${noun.label(it)}" } ?: "Show results"
}

data class BrowseState(
    val items: List<MediaItem> = emptyList(),
    val totalCount: Int? = null,
    val loadedCount: Int = 0,
    val isLoading: Boolean = false,
    val error: AppError? = null,
    val isFilterable: Boolean = false,
    val sort: ItemSort = ItemSort(),
    val filters: ItemFilters = ItemFilters(),
    val sheet: FilterSheet? = null,
    val isSortOpen: Boolean = false,
) {
    val sortOptions: List<SortOption> get() = sortOptions(sort)
    val isAwaitingItems: Boolean get() = isLoading && items.isEmpty()
    val canLoadMore: Boolean get() = !isLoading && hasMorePages
    val showsMoreFooter: Boolean get() = items.isNotEmpty() && hasMorePages
    private val hasMorePages: Boolean get() = error == null && totalCount?.let { loadedCount < it } ?: true
    val countLabel: String? get() = totalCount?.let { CountNoun.of(items).label(it - mergedCopies) }
    private val mergedCopies: Int get() = loadedCount - items.size
}

sealed interface BrowseAction {
    data object LoadMore : BrowseAction
    data object Retry : BrowseAction
    data object OpenFilters : BrowseAction
    data object CloseFilters : BrowseAction
    data object OpenSort : BrowseAction
    data object CloseSort : BrowseAction
    data class Sort(val field: SortField) : BrowseAction
    data class ToggleFilter(val kind: FilterGroupKind, val index: Int) : BrowseAction
    data object ResetFilters : BrowseAction
    data object ApplyFilters : BrowseAction
    data class CreateCollection(val name: String) : BrowseAction
}

class BrowseViewModel(
    private val target: BrowseTarget,
    private val repository: LibraryRepository,
    private val sorts: LibrarySorts,
    private val titles: UnifiedTitles,
) : ViewModel() {
    private val isFilterable: Boolean = target.itemTypes.isNotEmpty() && target.defaultSort == null
    private var choices = FilterChoices(emptyList(), target, repository.sessions.value)
    private val _state = MutableStateFlow(BrowseState(isFilterable = isFilterable, sort = if (isFilterable) sorts.sort(target) else ItemSort(), filters = target.filters))
    private var pager = pager()
    private var loaded: List<MediaItem> = emptyList()
    private var load: Job? = null
    private var count: Job? = null

    val state: StateFlow<BrowseState> = _state.asStateFlow()

    init {
        loadMore()
        if (isFilterable && target.fixedGenres.isEmpty()) loadGenres()
        viewModelScope.launch { repository.changes.collect(::refreshItem) }
        viewModelScope.launch { repository.artworkServerChanges.collect { reload { it } } }
    }

    fun onAction(action: BrowseAction) {
        when (action) {
            BrowseAction.LoadMore -> if (_state.value.canLoadMore) loadMore()
            BrowseAction.Retry -> {
                _state.update { it.copy(error = null) }
                loadMore()
            }
            BrowseAction.OpenFilters -> _state.update { it.copy(sheet = sheet(it.filters, it.totalCount)) }
            BrowseAction.CloseFilters -> _state.update { it.copy(sheet = null) }
            BrowseAction.OpenSort -> _state.update { it.copy(isSortOpen = true) }
            BrowseAction.CloseSort -> _state.update { it.copy(isSortOpen = false) }
            is BrowseAction.Sort -> sort(action.field)
            is BrowseAction.ToggleFilter -> editSheet { it.copy(filters = choices.toggle(it.filters, action.kind, action.index)) }
            BrowseAction.ResetFilters -> editSheet { it.copy(filters = ItemFilters()) }
            BrowseAction.ApplyFilters -> applySheet()
            is BrowseAction.CreateCollection -> createCollection(action.name.trim())
        }
    }

    private fun sheet(filters: ItemFilters, matchCount: Int?) =
        FilterSheet(filters, choices.groups(filters), matchCount, CountNoun.of(_state.value.items))

    private fun editSheet(change: (FilterSheet) -> FilterSheet) {
        val current = _state.value.sheet ?: return
        val edited = change(current)
        _state.update { it.copy(sheet = sheet(edited.filters, current.matchCount.takeIf { edited.filters == current.filters })) }
        if (edited.filters != current.filters) countMatches(edited.filters)
    }

    private fun countMatches(filters: ItemFilters) {
        count?.cancel()
        count = viewModelScope.launch {
            val total = try {
                coroutineScope { target.sources.map { async { repository.count(it.sourceId, it.parentId, target.itemTypes, target.applied(filters)) } }.awaitAll().sum() }
            } catch (_: AppException) {
                null
            }
            _state.update { state -> state.copy(sheet = state.sheet?.takeIf { it.filters == filters }?.copy(matchCount = total)) }
        }
    }

    private fun sort(field: SortField) {
        val sort = _state.value.sort.next(field)
        sorts.setSort(target, sort)
        reload { it.copy(sort = sort, isSortOpen = false) }
    }

    private fun applySheet() {
        val sheet = _state.value.sheet ?: return
        reload { it.copy(filters = sheet.filters, sheet = null) }
    }

    private fun createCollection(name: String) {
        val source = target.sources.firstOrNull() ?: return
        if (name.isEmpty()) return
        viewModelScope.launch {
            try {
                repository.createCollection(source.sourceId, name, itemId = null)
                reload { it }
            } catch (e: AppException) {
                _state.update { it.copy(error = e.error) }
            }
        }
    }

    private fun reload(change: (BrowseState) -> BrowseState) {
        load?.cancel()
        _state.update { change(it).copy(items = emptyList(), totalCount = null, loadedCount = 0, error = null) }
        loaded = emptyList()
        pager = pager()
        loadMore()
    }

    private fun pager(): MergedPager {
        val state = _state.value
        val sort = if (isFilterable) state.sort else target.defaultSort
        return MergedPager(target.sources, (sort ?: ItemSort()).order) { source, startIndex ->
            repository.items(source.sourceId, source.parentId, startIndex, target.itemTypes, sort, target.applied(state.filters))
        }
    }

    private fun loadMore() {
        _state.update { it.copy(isLoading = true) }
        val current = pager
        load = viewModelScope.launch {
            try {
                val page = current.next()
                val shownBefore = _state.value.items.size
                loaded = loaded + page
                val items = titles.merge(loaded)
                _state.update { it.copy(items = items, totalCount = current.totalCount, loadedCount = loaded.size, isLoading = false) }
                if (page.isNotEmpty() && items.size == shownBefore && _state.value.canLoadMore) loadMore()
            } catch (e: AppException) {
                _state.update { it.copy(isLoading = false, error = e.error) }
            }
        }
    }

    private suspend fun refreshItem(id: ItemId) {
        val stale = loaded.firstOrNull { it.id == id } ?: return
        val fresh = try {
            repository.item(stale.sourceId, id)
        } catch (_: AppException) {
            return
        }
        loaded = loaded.map { if (it.id == id && it.sourceId == stale.sourceId) fresh else it }
        val items = titles.merge(loaded)
        _state.update { it.copy(items = items) }
    }

    private fun loadGenres() {
        viewModelScope.launch {
            val genres = target.sources
                .map { source -> async { genres(source) } }
                .awaitAll()
                .flatten()
                .distinctBy { it.lowercase() }
                .sortedBy { it.lowercase() }
            choices = FilterChoices(genres, target, repository.sessions.value)
            _state.update { state -> state.copy(sheet = state.sheet?.let { sheet(it.filters, it.matchCount) }) }
        }
    }

    private suspend fun genres(source: BrowseSource): List<String> = try {
        repository.genres(source.sourceId, source.parentId, target.itemTypes)
    } catch (_: AppException) {
        emptyList()
    }
}
