package studio.gooofy.arclight.features.profiles.presentation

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
import studio.gooofy.arclight.core.model.ContentRating
import studio.gooofy.arclight.core.model.Profile
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.features.profiles.domain.LinkableServer
import studio.gooofy.arclight.features.profiles.domain.ProfileRepository

data class ServerLink(val key: String, val name: String, val user: String?)

data class LinkStep(
    val server: LinkableServer,
    val users: List<ServerUser> = emptyList(),
    val isLoading: Boolean = true,
    val chosen: ServerUser? = null,
    val password: String = "",
    val isSigningIn: Boolean = false,
    val error: AppError? = null,
)

data class PinSetup(val digits: Int = 0, val isConfirming: Boolean = false, val isMismatch: Boolean = false)

data class EditProfileState(
    val name: String,
    val avatar: Int,
    val isKid: Boolean,
    val maxRating: ContentRating,
    val requiresPin: Boolean,
    val isNew: Boolean,
    val canDelete: Boolean,
    val servers: List<ServerLink> = emptyList(),
    val link: LinkStep? = null,
    val pinSetup: PinSetup? = null,
    val isSaving: Boolean = false,
) {
    val initial: String get() = name.initial
    val canSave: Boolean get() = name.isNotBlank() && !isSaving
    val ratings: List<ContentRating> get() = ContentRating.entries
    val avatars: List<Int> get() = (0 until Profile.AVATAR_COUNT).toList()
}

sealed interface EditProfileAction {
    data class NameChanged(val value: String) : EditProfileAction
    data class ChooseAvatar(val index: Int) : EditProfileAction
    data class SetKid(val isKid: Boolean) : EditProfileAction
    data class ChooseRating(val rating: ContentRating) : EditProfileAction
    data class SetRequiresPin(val requires: Boolean) : EditProfileAction
    data class PinDigit(val digit: Int) : EditProfileAction
    data object PinDelete : EditProfileAction
    data object ClosePin : EditProfileAction
    data class OpenServer(val key: String) : EditProfileAction
    data class ChooseUser(val user: ServerUser) : EditProfileAction
    data class PasswordChanged(val value: String) : EditProfileAction
    data object SignIn : EditProfileAction
    data object Unlink : EditProfileAction
    data object CloseLink : EditProfileAction
    data object Save : EditProfileAction
    data object Delete : EditProfileAction
}

sealed interface EditProfileEffect {
    data object Finished : EditProfileEffect
}

class EditProfileViewModel(profileId: String?, private val repository: ProfileRepository) : ViewModel() {
    private val original = profileId?.let(repository::profile)
    private val id = original?.id ?: repository.newId()
    private val servers = repository.servers()
    private val currentLinks = repository.links(id)
    private val draftLinks = mutableMapOf<String, SourceSession?>()
    private var newPin: String? = null
    private var pinEntry = ""
    private var firstPin = ""

    private val _state = MutableStateFlow(initialState())
    private val _effects = Channel<EditProfileEffect>(Channel.BUFFERED)

    val state: StateFlow<EditProfileState> = _state.asStateFlow()
    val effects: Flow<EditProfileEffect> = _effects.receiveAsFlow()

    fun onAction(action: EditProfileAction) {
        when (action) {
            is EditProfileAction.NameChanged -> _state.update { it.copy(name = action.value) }
            is EditProfileAction.ChooseAvatar -> _state.update { it.copy(avatar = action.index) }
            is EditProfileAction.SetKid -> _state.update { it.copy(isKid = action.isKid) }
            is EditProfileAction.ChooseRating -> _state.update { it.copy(maxRating = action.rating) }
            is EditProfileAction.SetRequiresPin -> setRequiresPin(action.requires)
            is EditProfileAction.PinDigit -> enterPin(action.digit)
            EditProfileAction.PinDelete -> setPinEntry(pinEntry.dropLast(1))
            EditProfileAction.ClosePin -> _state.update { it.copy(pinSetup = null) }
            is EditProfileAction.OpenServer -> openServer(action.key)
            is EditProfileAction.ChooseUser -> chooseUser(action.user)
            is EditProfileAction.PasswordChanged -> updateLink { it.copy(password = action.value, error = null) }
            EditProfileAction.SignIn -> signIn()
            EditProfileAction.Unlink -> setLink(null)
            EditProfileAction.CloseLink -> _state.update { it.copy(link = null) }
            EditProfileAction.Save -> save()
            EditProfileAction.Delete -> delete()
        }
    }

    private fun initialState(): EditProfileState {
        val profile = original ?: Profile(id, "", avatar = repository.profiles.value.size % Profile.AVATAR_COUNT)
        return EditProfileState(
            name = profile.name,
            avatar = profile.avatar,
            isKid = profile.isKid,
            maxRating = profile.maxRating,
            requiresPin = profile.hasPin,
            isNew = original == null,
            canDelete = original != null && !original.isMain,
            servers = serverLinks(),
        )
    }

    private fun serverLinks(): List<ServerLink> = servers.map { server ->
        val session = if (server.key in draftLinks) draftLinks[server.key] else currentLinks[server.key]
        ServerLink(server.key, server.name, session?.let { it.username ?: it.name })
    }

    private fun setRequiresPin(requires: Boolean) {
        if (requires) {
            pinEntry = ""
            firstPin = ""
            _state.update { it.copy(pinSetup = PinSetup()) }
        } else {
            newPin = null
            _state.update { it.copy(requiresPin = false) }
        }
    }

    private fun enterPin(digit: Int) {
        val setup = _state.value.pinSetup ?: return
        if (pinEntry.length == PIN_LENGTH) return
        setPinEntry(pinEntry + digit)
        if (pinEntry.length < PIN_LENGTH) return
        when {
            !setup.isConfirming -> {
                firstPin = pinEntry
                pinEntry = ""
                _state.update { it.copy(pinSetup = PinSetup(isConfirming = true)) }
            }
            pinEntry == firstPin -> {
                newPin = pinEntry
                _state.update { it.copy(requiresPin = true, pinSetup = null) }
            }
            else -> {
                pinEntry = ""
                firstPin = ""
                _state.update { it.copy(pinSetup = PinSetup(isMismatch = true)) }
            }
        }
    }

    private fun setPinEntry(value: String) {
        pinEntry = value
        _state.update { state -> state.copy(pinSetup = state.pinSetup?.copy(digits = value.length)) }
    }

    private fun openServer(key: String) {
        val server = servers.firstOrNull { it.key == key } ?: return
        _state.update { it.copy(link = LinkStep(server)) }
        viewModelScope.launch {
            val step = try {
                LinkStep(server, repository.users(server), isLoading = false)
            } catch (e: AppException) {
                LinkStep(server, isLoading = false, error = e.error)
            }
            updateLink { step }
        }
    }

    private fun chooseUser(user: ServerUser) {
        updateLink { it.copy(chosen = user, password = "", error = null) }
        if (!user.hasPassword) signIn()
    }

    private fun signIn() {
        val step = _state.value.link ?: return
        val user = step.chosen ?: return
        updateLink { it.copy(isSigningIn = true, error = null) }
        viewModelScope.launch {
            try {
                setLink(repository.signIn(step.server, id, user.name, step.password))
            } catch (e: AppException) {
                updateLink { it.copy(isSigningIn = false, error = e.error) }
            }
        }
    }

    private fun setLink(session: SourceSession?) {
        val key = _state.value.link?.server?.key ?: return
        draftLinks[key] = session
        _state.update { it.copy(link = null, servers = serverLinks()) }
    }

    private fun updateLink(transform: (LinkStep) -> LinkStep) {
        _state.update { state -> state.copy(link = state.link?.let(transform)) }
    }

    private fun save() {
        val state = _state.value
        if (!state.canSave) return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val pinHash = when {
                !state.requiresPin -> null
                newPin != null -> repository.pinHash(id, newPin!!)
                else -> original?.pinHash
            }
            val profile = Profile(id, state.name.trim(), state.avatar, state.isKid, state.maxRating, pinHash)
            repository.save(profile, draftLinks)
            _effects.send(EditProfileEffect.Finished)
        }
    }

    private fun delete() {
        if (!_state.value.canDelete) return
        repository.delete(id)
        _effects.trySend(EditProfileEffect.Finished)
    }
}
