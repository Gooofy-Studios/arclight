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
import studio.gooofy.arclight.features.sources.domain.ServerRepository

data class AddServerState(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val isSubmitting: Boolean = false,
    val error: AppError? = null,
    val isSearching: Boolean = true,
    val discovered: List<DiscoveredServer> = emptyList(),
) {
    val canSubmit: Boolean get() = serverUrl.isNotBlank() && username.isNotBlank() && !isSubmitting
}

sealed interface AddServerAction {
    data class ServerUrlChanged(val value: String) : AddServerAction
    data class UsernameChanged(val value: String) : AddServerAction
    data class PasswordChanged(val value: String) : AddServerAction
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
            is AddServerAction.ServerUrlChanged -> _state.update { it.copy(serverUrl = action.value, error = null) }
            is AddServerAction.UsernameChanged -> _state.update { it.copy(username = action.value, error = null) }
            is AddServerAction.PasswordChanged -> _state.update { it.copy(password = action.value, error = null) }
            AddServerAction.Submit -> submit()
            is AddServerAction.ChooseDiscovered -> _state.update { it.copy(serverUrl = action.server.address, error = null) }
        }
    }

    private fun submit() {
        val current = _state.value
        if (!current.canSubmit) return
        _state.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            try {
                repository.addServer(current.serverUrl, current.username, current.password)
                _state.update { it.copy(isSubmitting = false) }
                _effects.send(AddServerEffect.ServerAdded)
            } catch (e: AppException) {
                _state.update { it.copy(isSubmitting = false, error = e.error) }
            }
        }
    }
}
