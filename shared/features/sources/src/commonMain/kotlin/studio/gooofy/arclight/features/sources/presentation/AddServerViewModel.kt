package studio.gooofy.arclight.features.sources.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.features.sources.domain.ServerRepository

data class AddServerState(
    val address: ServerAddressInput = ServerAddressInput(),
    val username: String = "",
    val password: String = "",
    val users: List<ServerUser> = emptyList(),
    val isSubmitting: Boolean = false,
    val error: AppError? = null,
    val isSearching: Boolean = true,
    val discovered: List<DiscoveredServer> = emptyList(),
) {
    val canSubmit: Boolean get() = address.isComplete && !isSubmitting
}

sealed interface AddServerAction {
    data class SchemeChanged(val scheme: ServerScheme) : AddServerAction
    data class HostChanged(val value: String) : AddServerAction
    data class PathChanged(val value: String) : AddServerAction
    data class UsernameChanged(val value: String) : AddServerAction
    data class PasswordChanged(val value: String) : AddServerAction
    data class PickUser(val user: ServerUser) : AddServerAction
    data object Submit : AddServerAction
    data class ChooseDiscovered(val server: DiscoveredServer) : AddServerAction
}

sealed interface AddServerEffect {
    data object ServerAdded : AddServerEffect
}

class AddServerViewModel(private val repository: ServerRepository) : ViewModel() {
    private val _state = MutableStateFlow(AddServerState())
    private val _effects = Channel<AddServerEffect>(Channel.BUFFERED)

    val state: StateFlow<AddServerState> = _state.asStateFlow()
    val effects: Flow<AddServerEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            val found = repository.discover()
            _state.update { it.copy(isSearching = false, discovered = found) }
        }
    }

    fun onAction(action: AddServerAction) {
        when (action) {
            is AddServerAction.SchemeChanged -> edit { copy(address = address.copy(scheme = action.scheme)) }
            is AddServerAction.HostChanged -> edit { copy(address = address.withHost(action.value)) }
            is AddServerAction.PathChanged -> edit { copy(address = address.copy(path = action.value)) }
            is AddServerAction.UsernameChanged -> _state.update { it.copy(username = action.value, error = null) }
            is AddServerAction.PasswordChanged -> _state.update { it.copy(password = action.value, error = null) }
            is AddServerAction.PickUser -> pick(action.user)
            AddServerAction.Submit -> submit()
            is AddServerAction.ChooseDiscovered -> edit { copy(address = address.withAddress(action.server.address)) }
        }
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
        viewModelScope.launch {
            try {
                val address = repository.reachableAddress(current.address.candidates)
                repository.checkNotAdded(address)
                if (current.username.isBlank()) listUsers(address) else signIn(address, current)
            } catch (e: AppException) {
                _state.update { it.copy(isSubmitting = false, error = e.error) }
            }
        }
    }

    private suspend fun listUsers(address: String) {
        val users = repository.publicUsers(address)
        _state.update { it.copy(isSubmitting = false, users = users, error = AppError.UsernameRequired.takeIf { users.isEmpty() }) }
    }

    private suspend fun signIn(address: String, current: AddServerState) {
        repository.addServer(address, current.username, current.password)
        _state.update { it.copy(isSubmitting = false) }
        _effects.send(AddServerEffect.ServerAdded)
    }
}
