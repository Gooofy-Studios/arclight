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
import studio.gooofy.arclight.features.trakt.domain.SignInCode
import studio.gooofy.arclight.features.trakt.domain.TraktEngine
import studio.gooofy.arclight.features.trakt.domain.TraktError
import studio.gooofy.arclight.features.trakt.domain.TraktOptions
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
    val options: TraktOptions = TraktOptions(),
    val code: SignInCode? = null,
) {
    val isConnected: Boolean get() = username != null
    val canSyncNow: Boolean get() = isConnected && !needsReconnect && options.canCompare && status != TraktStatus.Syncing
}

sealed interface TraktAction {
    data object Connect : TraktAction
    data object ConnectWithCode : TraktAction
    data class Returned(val url: String) : TraktAction
    data object SignInCancelled : TraktAction
    data object SignInFailed : TraktAction
    data object Disconnect : TraktAction
    data object SyncNow : TraktAction
    data class SetSendsPlays(val isOn: Boolean) : TraktAction
    data class SetSendsMarked(val isOn: Boolean) : TraktAction
    data class SetReceivesPlays(val isOn: Boolean) : TraktAction
}

sealed interface TraktEffect {
    data class OpenSignIn(val url: String) : TraktEffect
}

class TraktViewModel(
    private val accounts: TraktAccounts,
    private val signIn: TraktSignIn,
    private val engine: TraktEngine,
) : ViewModel() {
    private val _effects = Channel<TraktEffect>(Channel.BUFFERED)

    val effects: Flow<TraktEffect> = _effects.receiveAsFlow()

    val state: StateFlow<TraktState> = combine(accounts.active, signIn.state, engine.status, engine.waiting, accounts.activeOptions) { active, signInState, status, waiting, options ->
        TraktState(signIn.isAvailable, active?.connection?.username, active?.needsReconnect == true, status, waiting, signInState.isWorking, signInState.error, options, signInState.code)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, initialState())

    fun onAction(action: TraktAction) {
        when (action) {
            TraktAction.Connect -> viewModelScope.launch { _effects.send(TraktEffect.OpenSignIn(signIn.begin())) }
            TraktAction.ConnectWithCode -> signIn.beginWithCode()
            is TraktAction.Returned -> signIn.finish(action.url)
            TraktAction.SignInCancelled -> signIn.cancel()
            TraktAction.SignInFailed -> signIn.cancel(TraktError.Unknown)
            TraktAction.Disconnect -> viewModelScope.launch { signIn.disconnect() }
            TraktAction.SyncNow -> engine.syncNow()
            is TraktAction.SetSendsPlays -> change { it.copy(sendsPlays = action.isOn) }
            is TraktAction.SetSendsMarked -> change { it.copy(sendsMarked = action.isOn) }
            is TraktAction.SetReceivesPlays -> change { it.copy(receivesPlays = action.isOn) }
        }
    }

    private fun change(edit: (TraktOptions) -> TraktOptions) {
        val profileId = accounts.activeProfileId
        accounts.setOptions(profileId, edit(accounts.options(profileId)))
        engine.resume()
    }

    private fun initialState() = TraktState(
        signIn.isAvailable,
        accounts.current?.connection?.username,
        accounts.current?.needsReconnect == true,
        options = accounts.options(accounts.activeProfileId),
    )
}
