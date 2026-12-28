package studio.gooofy.arclight.features.sources.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.isHomeAddress
import studio.gooofy.arclight.features.sources.domain.ServerRepository

data class ServerAddress(val url: String, val isHome: Boolean, val isCurrent: Boolean)

data class UserStep(
    val users: List<ServerUser> = emptyList(),
    val isLoading: Boolean = true,
    val signedIn: ServerUser? = null,
    val chosen: ServerUser? = null,
    val password: String = "",
    val isSigningIn: Boolean = false,
    val error: AppError? = null,
) {
    val marked: ServerUser? get() = chosen ?: signedIn
}

data class AddressStep(
    val address: ServerAddressInput = ServerAddressInput(),
    val isSaving: Boolean = false,
    val error: AppError? = null,
) {
    val canSave: Boolean get() = address.isComplete && !isSaving
}

data class ServerSettingsState(
    val sourceId: String,
    val name: String = "",
    val username: String? = null,
    val addresses: List<ServerAddress> = emptyList(),
    val userStep: UserStep? = null,
    val addressStep: AddressStep? = null,
) {
    val canRemoveAddresses: Boolean get() = addresses.size > 1
}

sealed interface ServerSettingsAction {
    data object OpenUsers : ServerSettingsAction
    data class ChooseUser(val user: ServerUser) : ServerSettingsAction
    data class PasswordChanged(val value: String) : ServerSettingsAction
    data object SignIn : ServerSettingsAction
    data object CloseUsers : ServerSettingsAction
    data object OpenAddAddress : ServerSettingsAction
    data class AddressSchemeChanged(val scheme: ServerScheme) : ServerSettingsAction
    data class AddressHostChanged(val value: String) : ServerSettingsAction
    data class AddressPathChanged(val value: String) : ServerSettingsAction
    data object SaveAddress : ServerSettingsAction
    data object CloseAddress : ServerSettingsAction
    data class RemoveAddress(val url: String) : ServerSettingsAction
}

class ServerSettingsViewModel(sourceId: String, private val repository: ServerRepository) : ViewModel() {
    private var session: SourceSession? = repository.server(SourceId(sourceId))
    private val _state = MutableStateFlow(ServerSettingsState(sourceId).withSession(session))

    val state: StateFlow<ServerSettingsState> = _state.asStateFlow()

    init {
        if (session?.username == null) lookUpUsername()
    }

    fun onAction(action: ServerSettingsAction) {
        when (action) {
            ServerSettingsAction.OpenUsers -> openUsers()
            is ServerSettingsAction.ChooseUser -> chooseUser(action.user)
            is ServerSettingsAction.PasswordChanged -> updateUsers { it.copy(password = action.value, error = null) }
            ServerSettingsAction.SignIn -> signIn()
            ServerSettingsAction.CloseUsers -> _state.update { it.copy(userStep = null) }
            ServerSettingsAction.OpenAddAddress -> _state.update { it.copy(addressStep = AddressStep()) }
            is ServerSettingsAction.AddressSchemeChanged -> editAddress { copy(scheme = action.scheme) }
            is ServerSettingsAction.AddressHostChanged -> editAddress { withHost(action.value) }
            is ServerSettingsAction.AddressPathChanged -> editAddress { copy(path = action.value) }
            ServerSettingsAction.SaveAddress -> saveAddress()
            ServerSettingsAction.CloseAddress -> _state.update { it.copy(addressStep = null) }
            is ServerSettingsAction.RemoveAddress -> removeAddress(action.url)
        }
    }

    private fun lookUpUsername() {
        val current = session ?: return
        viewModelScope.launch {
            val name = try {
                repository.users(current.sourceId).firstOrNull { it.id == current.userId }?.name
            } catch (e: AppException) {
                null
            }
            name?.let { found -> _state.update { it.copy(username = found) } }
        }
    }

    private fun openUsers() {
        val current = session ?: return
        _state.update { it.copy(userStep = UserStep()) }
        viewModelScope.launch {
            val step = try {
                val users = repository.users(current.sourceId)
                UserStep(users, isLoading = false, signedIn = users.firstOrNull { it.id == current.userId })
            } catch (e: AppException) {
                UserStep(isLoading = false, error = e.error)
            }
            updateUsers { step }
        }
    }

    private fun chooseUser(user: ServerUser) {
        if (user.id == session?.userId) return _state.update { it.copy(userStep = null) }
        updateUsers { it.copy(chosen = user, password = "", error = null) }
        if (!user.hasPassword) signIn()
    }

    private fun signIn() {
        val current = session ?: return
        val user = _state.value.userStep?.chosen ?: return
        updateUsers { it.copy(isSigningIn = true, error = null) }
        viewModelScope.launch {
            try {
                val password = _state.value.userStep?.password.orEmpty()
                show(repository.switchUser(current.sourceId, user.name, password))
                _state.update { it.copy(userStep = null) }
            } catch (e: AppException) {
                updateUsers { it.copy(isSigningIn = false, error = e.error) }
            }
        }
    }

    private fun saveAddress() {
        val current = session ?: return
        val step = _state.value.addressStep ?: return
        if (!step.canSave) return
        updateAddress { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            try {
                show(repository.addAddress(current.sourceId, step.address.candidates))
                _state.update { it.copy(addressStep = null) }
            } catch (e: AppException) {
                updateAddress { it.copy(isSaving = false, error = e.error) }
            }
        }
    }

    private fun removeAddress(url: String) {
        val current = session ?: return
        show(repository.removeAddress(current.sourceId, url))
    }

    private fun show(updated: SourceSession) {
        session = updated
        _state.update { it.copy(sourceId = updated.sourceId.value).withSession(updated) }
    }

    private fun editAddress(change: ServerAddressInput.() -> ServerAddressInput) {
        updateAddress { it.copy(address = it.address.change(), error = null) }
    }

    private fun updateUsers(transform: (UserStep) -> UserStep) {
        _state.update { state -> state.copy(userStep = state.userStep?.let(transform)) }
    }

    private fun updateAddress(transform: (AddressStep) -> AddressStep) {
        _state.update { state -> state.copy(addressStep = state.addressStep?.let(transform)) }
    }
}

private fun ServerSettingsState.withSession(session: SourceSession?): ServerSettingsState {
    session ?: return this
    val urls = (listOf(session.baseUrl) + session.addresses).distinct()
    return copy(
        name = session.name,
        username = session.username,
        addresses = urls.map { ServerAddress(it, isHomeAddress(it), isCurrent = it == session.baseUrl) }.sortedByDescending { it.isHome },
    )
}
