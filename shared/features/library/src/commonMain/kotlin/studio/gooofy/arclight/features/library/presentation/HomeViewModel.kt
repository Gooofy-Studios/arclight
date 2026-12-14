package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.features.library.domain.LibraryGroup
import studio.gooofy.arclight.features.library.domain.LibraryRepository

data class ServerSection(
    val sourceId: SourceId,
    val name: String,
    val libraries: List<Library> = emptyList(),
    val error: AppError? = null,
)

data class RecentlyAddedRow(val library: LibraryGroup, val items: List<MediaItem>)

data class HomeState(
    val servers: List<ServerSection> = emptyList(),
    val continueWatching: List<MediaItem> = emptyList(),
    val nextUp: List<MediaItem> = emptyList(),
    val libraries: List<LibraryGroup> = emptyList(),
    val recentlyAdded: List<RecentlyAddedRow> = emptyList(),
    val isLoading: Boolean = false,
    val hasServers: Boolean = true,
)

sealed interface HomeAction {
    data object Refresh : HomeAction
    data class RemoveServer(val sourceId: SourceId) : HomeAction
}

class HomeViewModel(private val repository: LibraryRepository) : ViewModel() {
    private val _state = MutableStateFlow(HomeState())

    val state: StateFlow<HomeState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.sessions.collect(::load)
        }
    }

    fun onAction(action: HomeAction) {
        when (action) {
            HomeAction.Refresh -> viewModelScope.launch { load(repository.sessions.value) }
            is HomeAction.RemoveServer -> repository.removeServer(action.sourceId)
        }
    }

    private suspend fun load(sessions: List<SourceSession>) {
        _state.update { it.copy(isLoading = true, hasServers = sessions.isNotEmpty()) }
        val servers = coroutineScope { sessions.map { async { serverHome(it) } }.awaitAll() }
        val continueWatching = servers.flatMap { it.continueWatching }
            .sortedByDescending { it.userData.lastPlayedAt }
            .take(CONTINUE_WATCHING_SIZE)
        val resuming = continueWatching.mapTo(mutableSetOf()) { it.id }
        val libraries = LibraryGroup.group(servers.flatMap { it.section.libraries })
        _state.update {
            it.copy(
                servers = servers.map(ServerHome::section),
                continueWatching = continueWatching,
                nextUp = servers.flatMap { server -> server.nextUp }.filterNot { item -> item.id in resuming }.take(NEXT_UP_SIZE),
                libraries = libraries,
            )
        }
        val recentlyAdded = coroutineScope { libraries.map { async { recentlyAddedRow(it) } }.awaitAll() }
        _state.update { it.copy(recentlyAdded = recentlyAdded.filter { row -> row.items.isNotEmpty() }, isLoading = false) }
    }

    private suspend fun serverHome(session: SourceSession): ServerHome = coroutineScope {
        val continueWatching = async { rowOrEmpty { repository.continueWatching(session.sourceId) } }
        val nextUp = async { rowOrEmpty { repository.nextUp(session.sourceId) } }
        ServerHome(section(session), continueWatching.await(), nextUp.await())
    }

    private suspend fun recentlyAddedRow(library: LibraryGroup): RecentlyAddedRow = coroutineScope {
        val items = library.libraries
            .map { async { rowOrEmpty { repository.recentlyAdded(it.sourceId, ItemId(it.id.value)) } } }
            .awaitAll()
            .flatten()
            .sortedByDescending { it.addedAt }
            .take(RECENTLY_ADDED_SIZE)
        RecentlyAddedRow(library, items)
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

    private data class ServerHome(
        val section: ServerSection,
        val continueWatching: List<MediaItem>,
        val nextUp: List<MediaItem>,
    )

    private companion object {
        const val CONTINUE_WATCHING_SIZE = 50
        const val NEXT_UP_SIZE = 4
        const val RECENTLY_ADDED_SIZE = 20
    }
}
