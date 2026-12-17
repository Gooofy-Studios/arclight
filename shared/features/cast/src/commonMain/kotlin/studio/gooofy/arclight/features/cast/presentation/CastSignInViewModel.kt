package studio.gooofy.arclight.features.cast.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.features.cast.data.CastReceiverHost
import studio.gooofy.arclight.features.cast.data.CastSignIn

data class CastSignInState(val request: CastSignIn? = null, val isSigningIn: Boolean = false, val failed: Boolean = false)

sealed interface CastSignInAction {
    data class SignIn(val password: String) : CastSignInAction
    data object Cancel : CastSignInAction
}

class CastSignInViewModel(private val host: CastReceiverHost) : ViewModel() {
    private val _state = MutableStateFlow(CastSignInState())

    val state: StateFlow<CastSignInState> = _state.asStateFlow()

    init {
        viewModelScope.launch { host.signIn.collect { _state.value = CastSignInState(it) } }
    }

    fun onAction(action: CastSignInAction) {
        val request = _state.value.request ?: return
        when (action) {
            is CastSignInAction.SignIn -> signIn(request, action.password)
            CastSignInAction.Cancel -> host.cancelSignIn(request)
        }
    }

    private fun signIn(request: CastSignIn, password: String) {
        _state.update { it.copy(isSigningIn = true, failed = false) }
        viewModelScope.launch {
            if (!host.signIn(request, password)) _state.update { it.copy(isSigningIn = false, failed = true) }
        }
    }
}
