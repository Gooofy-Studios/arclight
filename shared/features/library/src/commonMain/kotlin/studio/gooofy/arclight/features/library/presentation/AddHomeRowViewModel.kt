package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.LibraryType
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.player.TitleList
import studio.gooofy.arclight.core.player.TitleLists
import studio.gooofy.arclight.features.library.domain.BrowseSource
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.domain.HomeLayoutRepository
import studio.gooofy.arclight.features.library.domain.HomeLibraries
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.domain.HomeRowSetting
import studio.gooofy.arclight.features.library.domain.LibraryGroup
import studio.gooofy.arclight.features.library.domain.LibraryRepository

data class FilteredRowDraft(val library: LibraryGroup, val filters: ItemFilters, val groups: List<FilterGroup>) {
    val canAdd: Boolean get() = !filters.isEmpty
    val title: String get() = if (canAdd) HomeRow.Filtered(library.name, filters).title else library.name
}

data class AddHomeRowState(
    val libraries: List<LibraryGroup> = emptyList(),
    val collections: List<MediaItem> = emptyList(),
    val playlists: List<MediaItem> = emptyList(),
    val lists: List<TitleList> = emptyList(),
    val draft: FilteredRowDraft? = null,
    val isLoading: Boolean = true,
)

sealed interface AddHomeRowAction {
    data class ChooseLibrary(val library: LibraryGroup) : AddHomeRowAction
    data object CloseLibrary : AddHomeRowAction
    data class ToggleFilter(val kind: FilterGroupKind, val index: Int) : AddHomeRowAction
    data object AddFiltered : AddHomeRowAction
    data class AddFolder(val item: MediaItem) : AddHomeRowAction
    data class AddList(val list: TitleList) : AddHomeRowAction
}

sealed interface AddHomeRowEffect {
    data object Added : AddHomeRowEffect
}

class AddHomeRowViewModel(
    private val repository: LibraryRepository,
    private val layout: HomeLayoutRepository,
    private val lists: TitleLists = TitleLists.None,
) : ViewModel() {
    private val _state = MutableStateFlow(AddHomeRowState())
    private val _effects = Channel<AddHomeRowEffect>(Channel.BUFFERED)
    private var libraries = HomeLibraries(emptyList(), emptyList())
    private var choices = FilterChoices(emptyList(), includesMediaFilters = true)

    val state: StateFlow<AddHomeRowState> = _state.asStateFlow()
    val effects: Flow<AddHomeRowEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch { load() }
        viewModelScope.launch { loadLists() }
    }

    fun onAction(action: AddHomeRowAction) {
        when (action) {
            is AddHomeRowAction.ChooseLibrary -> chooseLibrary(action.library)
            AddHomeRowAction.CloseLibrary -> _state.update { it.copy(draft = null) }
            is AddHomeRowAction.ToggleFilter -> _state.value.draft?.let { draft ->
                val filters = choices.toggle(draft.filters, action.kind, action.index)
                _state.update { it.copy(draft = draft.copy(filters = filters, groups = choices.groups(filters))) }
            }
            AddHomeRowAction.AddFiltered -> _state.value.draft?.takeIf { it.canAdd }?.let { add(HomeRow.Filtered(it.library.name, it.filters)) }
            is AddHomeRowAction.AddFolder -> add(action.item.folderRow)
            is AddHomeRowAction.AddList -> add(HomeRow.Listed(action.list.id, action.list.name))
        }
    }

    private suspend fun load() {
        libraries = HomeLibraries.load(repository)
        val groups = libraries.libraries
        val collections = coroutineScope {
            groups.filter { it.browseTarget.offersCollections }.flatMap { it.browseTarget.collections.sources }.map { async { folders(it, setOf(MediaItemType.Collection)) } }.awaitAll()
        }
        val playlists = coroutineScope {
            groups.filter { it.type == LibraryType.Playlists }.flatMap { it.browseTarget.sources }.map { async { folders(it, emptySet()) } }.awaitAll()
        }
        _state.update {
            it.copy(
                libraries = groups.filter { group -> group.type != LibraryType.Playlists },
                collections = collections.flatten().sortedBy { item -> item.headline.lowercase() },
                playlists = playlists.flatten().filter { item -> item.type == MediaItemType.Playlist },
                isLoading = false,
            )
        }
    }

    private suspend fun loadLists() {
        val lists = try {
            lists.lists()
        } catch (_: AppException) {
            emptyList()
        }
        _state.update { it.copy(lists = lists) }
    }

    private suspend fun folders(source: BrowseSource, types: Set<MediaItemType>): List<MediaItem> = try {
        repository.items(source.sourceId, source.parentId, 0, types, ItemSort()).items
    } catch (_: AppException) {
        emptyList()
    }

    private fun chooseLibrary(library: LibraryGroup) {
        val target = library.browseTarget
        choices = FilterChoices(emptyList(), target.includesMediaFilters)
        _state.update { it.copy(draft = FilteredRowDraft(library, ItemFilters(), choices.groups(ItemFilters()))) }
        viewModelScope.launch {
            choices = FilterChoices(genres(target), target.includesMediaFilters)
            _state.update { state ->
                state.copy(draft = state.draft?.takeIf { it.library == library }?.let { it.copy(groups = choices.groups(it.filters)) } ?: state.draft)
            }
        }
    }

    private suspend fun genres(target: BrowseTarget): List<String> = coroutineScope {
        target.sources.map { source ->
            async {
                try {
                    repository.genres(source.sourceId, source.parentId, target.itemTypes)
                } catch (_: AppException) {
                    emptyList()
                }
            }
        }.awaitAll().flatten().distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    }

    private fun add(row: HomeRow) {
        val rows = libraries.rows(layout).filterNot { it.row == row }
        layout.save(rows + HomeRowSetting(row))
        _effects.trySend(AddHomeRowEffect.Added)
    }
}

private val MediaItem.folderRow: HomeRow.Folder
    get() = HomeRow.Folder(sourceId.value, id.value, headline, isPlaylist = type == MediaItemType.Playlist)

val BrowseTarget.includesMediaFilters: Boolean
    get() = itemTypes.any { it != MediaItemType.Series }
