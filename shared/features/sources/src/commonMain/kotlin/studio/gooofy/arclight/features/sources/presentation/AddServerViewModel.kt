package studio.gooofy.arclight.features.sources.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.LinkedServer
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.features.sources.domain.LocatedServer
import studio.gooofy.arclight.features.sources.domain.ServerRepository

data class AddServerState(
    val kind: SourceKind? = null,
    val address: ServerAddressInput = ServerAddressInput(),
    val username: String = "",
    val password: String = "",
    val users: List<ServerUser> = emptyList(),
    val isSubmitting: Boolean = false,
    val error: AppError? = null,
    val isSearching: Boolean = true,
    val discovered: List<DiscoveredServer> = emptyList(),
    val link: LinkState? = null,
) {
    val canSubmit: Boolean get() = address.isComplete && !isSubmitting
}

sealed interface AddServerAction {
    data class ChooseKind(val kind: SourceKind) : AddServerAction
    data object BackToSources : AddServerAction
    data class SchemeChanged(val scheme: ServerScheme) : AddServerAction
    data class HostChanged(val value: String) : AddServerAction
    data class PathChanged(val value: String) : AddServerAction
    data class UsernameChanged(val value: String) : AddServerAction
    data class PasswordChanged(val value: String) : AddServerAction
    data class PickUser(val user: ServerUser) : AddServerAction
    data object Submit : AddServerAction
    data class ChooseLinkedServer(val server: LinkedServer) : AddServerAction
    data object RetryLink : AddServerAction
    data class ChooseDiscovered(val server: DiscoveredServer) : AddServerAction
    data object SearchAgain : AddServerAction
}

sealed interface AddServerEffect {
    data object ServerAdded : AddServerEffect
}

class AddServerViewModel(private val repository: ServerRepository) : ViewModel() {
    private val _state = MutableStateFlow(AddServerState())
    private val _effects = Channel<AddServerEffect>(Channel.BUFFERED)
    private val linkFlow = AccountLinkFlow(repository) { change -> _state.update { it.copy(link = change(it.link ?: LinkState(repository.linkUrl))) } }
    private var submission: Job? = null

    val state: StateFlow<AddServerState> = _state.asStateFlow()
    val effects: Flow<AddServerEffect> = _effects.receiveAsFlow()

    init {
        search()
    }

    fun onAction(action: AddServerAction) {
        when (action) {
            is AddServerAction.ChooseKind -> choose(action.kind)
            AddServerAction.BackToSources -> backToSources()
            is AddServerAction.SchemeChanged -> edit { copy(address = address.copy(scheme = action.scheme)) }
            is AddServerAction.HostChanged -> edit { copy(address = address.withHost(action.value)) }
            is AddServerAction.PathChanged -> edit { copy(address = address.copy(path = action.value)) }
            is AddServerAction.UsernameChanged -> _state.update { it.copy(username = action.value, error = null) }
            is AddServerAction.PasswordChanged -> _state.update { it.copy(password = action.value, error = null) }
            is AddServerAction.PickUser -> pick(action.user)
            AddServerAction.Submit -> submit()
            is AddServerAction.ChooseLinkedServer -> link { add(action.server) }
            AddServerAction.RetryLink -> link { link() }
            is AddServerAction.ChooseDiscovered -> edit { copy(kind = action.server.kind, address = address.withAddress(action.server.address)) }
            AddServerAction.SearchAgain -> if (!_state.value.isSearching) search()
        }
    }

    private fun search() {
        _state.update { it.copy(isSearching = true) }
        viewModelScope.launch {
            val found = repository.discover()
            _state.update { it.copy(isSearching = false, discovered = found) }
        }
    }

    private fun choose(kind: SourceKind) {
        _state.update { it.copy(kind = kind) }
        if (kind.linksAccount) link { link() }
    }

    private fun link(step: suspend AccountLinkFlow.() -> Boolean) {
        submission?.cancel()
        submission = viewModelScope.launch { if (linkFlow.step()) _effects.send(AddServerEffect.ServerAdded) }
    }

    private fun backToSources() {
        submission?.cancel()
        _state.update { AddServerState(isSearching = it.isSearching, discovered = it.discovered) }
    }

    private fun edit(change: AddServerState.() -> AddServerState) {
        _state.update { it.change().copy(users = emptyList(), error = null) }
    }

    private fun pick(user: ServerUser) {
        _state.update { it.copy(username = user.name, password = "", users = emptyList(), error = null) }
        if (!user.hasPassword) submit()
    }

    private fun submit() {
        val current = _state.value
        if (!current.canSubmit) return
        _state.update { it.copy(isSubmitting = true, error = null) }
        submission = viewModelScope.launch {
            try {
                val server = repository.locate(current.address.candidates, current.kind ?: SourceKind.Emby)
                repository.checkNotAdded(server)
                if (current.username.isBlank()) listUsers(server) else signIn(server, current)
            } catch (e: AppException) {
                _state.update { it.copy(isSubmitting = false, error = e.error) }
            }
        }
    }

    private suspend fun listUsers(server: LocatedServer) {
        val users = repository.publicUsers(server)
        _state.update { it.copy(isSubmitting = false, users = users, error = AppError.UsernameRequired.takeIf { users.isEmpty() }) }
    }

    private suspend fun signIn(server: LocatedServer, current: AddServerState) {
        repository.addServer(server, current.username, current.password)
        _state.update { it.copy(isSubmitting = false) }
        _effects.send(AddServerEffect.ServerAdded)
    }
}
