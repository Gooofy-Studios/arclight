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
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.features.profiles.domain.ProfileRepository

const val PIN_LENGTH = 4

data class PinState(
    val profile: ProfileTile,
    val digits: Int = 0,
    val isWrong: Boolean = false,
    val resetUser: ServerUser? = null,
    val isResetting: Boolean = false,
    val password: String = "",
    val isChecking: Boolean = false,
    val isPasswordWrong: Boolean = false,
) {
    val canReset: Boolean get() = resetUser != null
}

sealed interface PinAction {
    data class Digit(val digit: Int) : PinAction
    data object Delete : PinAction
    data object Forgot : PinAction
    data object CancelReset : PinAction
    data class PasswordChanged(val value: String) : PinAction
    data object SubmitPassword : PinAction
}

sealed interface PinEffect {
    data object Unlocked : PinEffect
}

class PinViewModel(private val profileId: String, private val repository: ProfileRepository) : ViewModel() {
    private val profile = requireNotNull(repository.profile(profileId))
    private val _state = MutableStateFlow(PinState(profile.tile))
    private val _effects = Channel<PinEffect>(Channel.BUFFERED)
    private var entered = ""

    val state: StateFlow<PinState> = _state.asStateFlow()
    val effects: Flow<PinEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            val user = repository.pinResetUser(profileId)
            _state.update { it.copy(resetUser = user) }
        }
    }

    fun onAction(action: PinAction) {
        when (action) {
            is PinAction.Digit -> enter(action.digit)
            PinAction.Delete -> setEntered(entered.dropLast(1))
            PinAction.Forgot -> _state.update { it.copy(isResetting = true) }
            PinAction.CancelReset -> _state.update { it.copy(isResetting = false, password = "", isPasswordWrong = false) }
            is PinAction.PasswordChanged -> _state.update { it.copy(password = action.value, isPasswordWrong = false) }
            PinAction.SubmitPassword -> submitPassword()
        }
    }

    private fun enter(digit: Int) {
        if (entered.length == PIN_LENGTH) return
        setEntered(entered + digit)
        if (entered.length == PIN_LENGTH) viewModelScope.launch { check(entered) }
    }

    private suspend fun check(pin: String) {
        if (repository.pinMatches(profile, pin)) {
            _effects.send(PinEffect.Unlocked)
        } else {
            entered = ""
            _state.update { it.copy(digits = 0, isWrong = true) }
        }
    }

    private fun submitPassword() {
        _state.update { it.copy(isChecking = true) }
        viewModelScope.launch {
            val matches = repository.passwordMatches(profileId, _state.value.password)
            _state.update { it.copy(isChecking = false, isPasswordWrong = !matches) }
            if (matches) {
                repository.removePin(profileId)
                _effects.send(PinEffect.Unlocked)
            }
        }
    }

    private fun setEntered(value: String) {
        entered = value
        _state.update { it.copy(digits = value.length, isWrong = false) }
    }
}
