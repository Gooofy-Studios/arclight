package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.features.library.domain.HomeLayout
import studio.gooofy.arclight.features.library.domain.HomeLayoutRepository
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.domain.HomeRowSetting
import studio.gooofy.arclight.features.library.domain.LibraryGroup
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.itemId

data class ServerSection(
    val sourceId: SourceId,
    val name: String,
    val libraries: List<Library> = emptyList(),
    val error: AppError? = null,
)

sealed interface HomeSection {
    data class ContinueWatching(val items: List<MediaItem>) : HomeSection
    data class NextUp(val items: List<MediaItem>) : HomeSection
    data class Libraries(val libraries: List<LibraryGroup>) : HomeSection
    data class Items(val title: String, val items: List<MediaItem>) : HomeSection
}

data class HomeState(
    val servers: List<ServerSection> = emptyList(),
    val sections: List<HomeSection> = emptyList(),
    val isLoading: Boolean = false,
    val hasServers: Boolean = true,
)

sealed interface HomeAction {
    data object Refresh : HomeAction
    data class RemoveServer(val sourceId: SourceId) : HomeAction
}

class HomeViewModel(
    private val repository: LibraryRepository,
    private val layout: HomeLayoutRepository,
    private val pro: ProAccess,
) : ViewModel() {
    private val _state = MutableStateFlow(HomeState())
    private var input = HomeInput(emptyList(), null)

    val state: StateFlow<HomeState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(repository.sessions, layout.saved, pro.isPro.distinctUntilChanged()) { sessions, saved, isPro ->
                HomeInput(sessions, saved.takeIf { isPro })
            }.collectLatest {
                input = it
                load(it)
            }
        }
    }

    fun onAction(action: HomeAction) {
        when (action) {
            HomeAction.Refresh -> viewModelScope.launch { load(input) }
            is HomeAction.RemoveServer -> repository.removeServer(action.sourceId)
        }
    }

    private suspend fun load(input: HomeInput) {
        _state.update { it.copy(isLoading = true, hasServers = input.sessions.isNotEmpty()) }
        val servers = coroutineScope { input.sessions.map { async { serverHome(it) } }.awaitAll() }
        val content = HomeContent(servers, input.sessions)
        val rows = HomeLayout.rows(input.saved, content.libraries).filter(HomeRowSetting::shown).map(HomeRowSetting::row)
        _state.update { it.copy(servers = servers.map(ServerHome::section), sections = rows.mapNotNull(content::fixedSection)) }
        val sections = coroutineScope { rows.map { async { content.fixedSection(it) ?: itemsSection(it, content) } }.awaitAll() }
        _state.update { it.copy(sections = sections.filterNotNull(), isLoading = false) }
    }

    private suspend fun itemsSection(row: HomeRow, content: HomeContent): HomeSection? {
        val items = when (row) {
            is HomeRow.RecentlyAdded -> content.library(row.library)?.let { recentlyAdded(it) }
            is HomeRow.Filtered -> content.library(row.library)?.let { filtered(it, row) }
            is HomeRow.Folder -> if (content.hasSource(row.sourceId)) folderItems(row) else null
            else -> null
        }
        return items?.takeIf { it.isNotEmpty() }?.let { HomeSection.Items(row.title, it) }
    }

    private suspend fun recentlyAdded(library: LibraryGroup): List<MediaItem> =
        newest(library) { rowOrEmpty { repository.recentlyAdded(it.sourceId, it.itemId) } }

    private suspend fun filtered(library: LibraryGroup, row: HomeRow.Filtered): List<MediaItem> =
        newest(library) { rowOrEmpty { repository.items(it.sourceId, it.itemId, 0, library.browseTarget.itemTypes, NEWEST, row.filters).items } }

    private suspend fun folderItems(row: HomeRow.Folder): List<MediaItem> = rowOrEmpty {
        val sourceId = SourceId(row.sourceId)
        val itemId = ItemId(row.itemId)
        val items = if (row.isPlaylist) repository.playlistItems(sourceId, itemId) else repository.items(sourceId, itemId, 0, sort = RELEASE_ORDER).items
        items.take(ROW_SIZE)
    }

    private suspend fun newest(library: LibraryGroup, load: suspend (Library) -> List<MediaItem>): List<MediaItem> = coroutineScope {
        library.libraries.map { async { load(it) } }.awaitAll().flatten().sortedByDescending { it.addedAt }.take(ROW_SIZE)
    }

    private suspend fun serverHome(session: SourceSession): ServerHome = coroutineScope {
        val continueWatching = async { rowOrEmpty { repository.continueWatching(session.sourceId) } }
        val nextUp = async { rowOrEmpty { repository.nextUp(session.sourceId) } }
        ServerHome(section(session), continueWatching.await(), nextUp.await())
    }

    private suspend fun section(session: SourceSession): ServerSection = try {
        ServerSection(session.sourceId, session.name, repository.libraries(session.sourceId))
    } catch (e: AppException) {
        ServerSection(session.sourceId, session.name, error = e.error)
    }

    private inline fun rowOrEmpty(load: () -> List<MediaItem>): List<MediaItem> = try {
        load()
    } catch (_: AppException) {
        emptyList()
    }

    private data class HomeInput(val sessions: List<SourceSession>, val saved: List<HomeRowSetting>?)

    private class HomeContent(servers: List<ServerHome>, private val sessions: List<SourceSession>) {
        val continueWatching = servers.flatMap { it.continueWatching }.sortedByDescending { it.userData.lastPlayedAt }.take(CONTINUE_WATCHING_SIZE)
        val nextUp = continueWatching.mapTo(mutableSetOf()) { it.id }.let { resuming ->
            servers.flatMap { it.nextUp }.filterNot { it.id in resuming }.take(NEXT_UP_SIZE)
        }
        val libraries = LibraryGroup.group(servers.flatMap { it.section.libraries })

        fun fixedSection(row: HomeRow): HomeSection? = when (row) {
            HomeRow.ContinueWatching -> HomeSection.ContinueWatching(continueWatching).takeIf { continueWatching.isNotEmpty() }
            HomeRow.NextUp -> HomeSection.NextUp(nextUp).takeIf { nextUp.isNotEmpty() }
            HomeRow.MyLibrary -> HomeSection.Libraries(libraries)
            else -> null
        }

        fun library(name: String): LibraryGroup? = libraries.firstOrNull { it.name.equals(name, ignoreCase = true) }

        fun hasSource(sourceId: String): Boolean = sessions.any { it.sourceId.value == sourceId }
    }

    private data class ServerHome(
        val section: ServerSection,
        val continueWatching: List<MediaItem>,
        val nextUp: List<MediaItem>,
    )

    private companion object {
        const val CONTINUE_WATCHING_SIZE = 50
        const val NEXT_UP_SIZE = 4
        const val ROW_SIZE = 20
        val NEWEST = ItemSort(SortField.DateAdded)
        val RELEASE_ORDER = ItemSort(SortField.ReleaseDate, descending = false)
    }
}
