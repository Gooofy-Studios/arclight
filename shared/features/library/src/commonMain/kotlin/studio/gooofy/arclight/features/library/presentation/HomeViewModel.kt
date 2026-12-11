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
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.features.library.domain.LibraryRepository

data class ServerSection(
    val sourceId: SourceId,
    val name: String,
    val libraries: List<Library> = emptyList(),
    val error: AppError? = null,
)

data class HomeState(
    val servers: List<ServerSection> = emptyList(),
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
        val sections = coroutineScope { sessions.map { async { section(it) } }.awaitAll() }
        _state.update { it.copy(servers = sections, isLoading = false) }
    }

    private suspend fun section(session: SourceSession): ServerSection = try {
        ServerSection(session.sourceId, session.name, repository.libraries(session.sourceId))
    } catch (e: AppException) {
        ServerSection(session.sourceId, session.name, error = e.error)
    }
}
