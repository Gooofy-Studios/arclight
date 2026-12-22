package studio.gooofy.arclight.features.trakt.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import studio.gooofy.arclight.features.trakt.data.TraktAccounts
import studio.gooofy.arclight.features.trakt.domain.TraktEngine
import studio.gooofy.arclight.features.trakt.domain.TraktError
import studio.gooofy.arclight.features.trakt.domain.TraktSignIn
import studio.gooofy.arclight.features.trakt.domain.TraktStatus

data class TraktState(
    val isAvailable: Boolean = false,
    val username: String? = null,
    val needsReconnect: Boolean = false,
    val status: TraktStatus = TraktStatus.Idle,
    val waiting: Int = 0,
    val isConnecting: Boolean = false,
    val error: TraktError? = null,
) {
    val isConnected: Boolean get() = username != null
}

sealed interface TraktAction {
    data object Connect : TraktAction
    data class Returned(val url: String) : TraktAction
    data object SignInCancelled : TraktAction
    data object SignInFailed : TraktAction
    data object Disconnect : TraktAction
}

sealed interface TraktEffect {
    data class OpenSignIn(val url: String) : TraktEffect
}

class TraktViewModel(
    accounts: TraktAccounts,
    private val signIn: TraktSignIn,
    engine: TraktEngine,
) : ViewModel() {
    private val _effects = Channel<TraktEffect>(Channel.BUFFERED)

    val effects: Flow<TraktEffect> = _effects.receiveAsFlow()

    val state: StateFlow<TraktState> = combine(accounts.active, signIn.state, engine.status, engine.waiting) { active, signInState, status, waiting ->
        TraktState(signIn.isAvailable, active?.connection?.username, active?.needsReconnect == true, status, waiting, signInState.isWorking, signInState.error)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, initialState(accounts))

    fun onAction(action: TraktAction) {
        when (action) {
            TraktAction.Connect -> viewModelScope.launch { _effects.send(TraktEffect.OpenSignIn(signIn.begin())) }
            is TraktAction.Returned -> signIn.finish(action.url)
            TraktAction.SignInCancelled -> signIn.cancel()
            TraktAction.SignInFailed -> signIn.cancel(TraktError.Unknown)
            TraktAction.Disconnect -> viewModelScope.launch { signIn.disconnect() }
        }
    }

    private fun initialState(accounts: TraktAccounts) =
        TraktState(signIn.isAvailable, accounts.current?.connection?.username, accounts.current?.needsReconnect == true)
}
