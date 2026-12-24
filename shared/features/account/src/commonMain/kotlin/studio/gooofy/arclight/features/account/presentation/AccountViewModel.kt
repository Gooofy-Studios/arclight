package studio.gooofy.arclight.features.account.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.features.account.domain.Account
import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountException
import studio.gooofy.arclight.features.account.domain.AccountNumber
import studio.gooofy.arclight.features.account.domain.AccountRepository
import studio.gooofy.arclight.features.account.domain.SwitchAnswer
import studio.gooofy.arclight.features.account.domain.SyncChoices
import studio.gooofy.arclight.features.account.domain.SyncEngine
import studio.gooofy.arclight.core.model.SyncGroup
import studio.gooofy.arclight.features.account.domain.SyncProgress
import kotlin.time.Duration.Companion.seconds

enum class AccountActivity { Creating, SigningIn, SigningOut, Deleting }

data class AccountState(
    val isAvailable: Boolean,
    val account: Account? = null,
    val entry: String = "",
    val activity: AccountActivity? = null,
    val error: AccountError? = null,
    val isNew: Boolean = false,
    val syncGroups: Set<SyncGroup> = SyncGroup.entries.toSet(),
    val syncProgress: SyncProgress? = null,
    val asksAboutSwitch: Boolean = false,
) {
    val isBusy: Boolean get() = activity != null
    val canSignIn: Boolean get() = !isBusy && AccountNumber.parse(entry) != null
    val syncsServers: Boolean get() = account != null && SyncGroup.Servers in syncGroups
}

sealed interface AccountAction {
    data object Create : AccountAction
    data class EntryChanged(val text: String) : AccountAction
    data object SignIn : AccountAction
    data class SignOut(val removesItems: Boolean) : AccountAction
    data object Delete : AccountAction
    data object SavedNumber : AccountAction
    data object SyncNow : AccountAction
    data class AnswerSwitch(val answer: SwitchAnswer) : AccountAction
    data class SetSync(val group: SyncGroup, val enabled: Boolean) : AccountAction
}

class AccountViewModel(
    private val repository: AccountRepository,
    private val syncChoices: SyncChoices,
    private val syncEngine: SyncEngine,
) : ViewModel() {
    private val _state = MutableStateFlow(AccountState(repository.isAvailable, repository.account.value, syncGroups = syncChoices.enabled.value))

    val state: StateFlow<AccountState> = _state.asStateFlow()

    init {
        viewModelScope.launch { repository.account.collect { account -> _state.update { it.copy(account = account) } } }
        viewModelScope.launch { syncChoices.enabled.collect { groups -> _state.update { it.copy(syncGroups = groups) } } }
        viewModelScope.launch { syncEngine.asksAboutSwitch.collect { asks -> _state.update { it.copy(asksAboutSwitch = asks) } } }
        viewModelScope.launch { syncEngine.progress.collectLatest(::showSyncProgress) }
    }

    fun onAction(action: AccountAction) {
        when (action) {
            AccountAction.Create -> run(AccountActivity.Creating) { repository.create(); finish(isNew = true) }
            is AccountAction.EntryChanged -> _state.update { it.copy(entry = AccountNumber.typed(action.text), error = null) }
            AccountAction.SignIn -> signIn()
            is AccountAction.SignOut -> run(AccountActivity.SigningOut) { signOut(action.removesItems); finish(isNew = false) }
            AccountAction.Delete -> run(AccountActivity.Deleting) { repository.delete(); finish(isNew = false) }
            AccountAction.SavedNumber -> _state.update { it.copy(isNew = false) }
            AccountAction.SyncNow -> viewModelScope.launch { syncEngine.sync() }
            is AccountAction.AnswerSwitch -> syncEngine.answerSwitch(action.answer)
            is AccountAction.SetSync -> syncChoices.set(action.group, action.enabled)
        }
    }

    private suspend fun showSyncProgress(progress: SyncProgress?) {
        if (progress == null) delay(SYNC_FINISHED_HOLD)
        _state.update { it.copy(syncProgress = progress) }
    }

    private fun signIn() {
        val number = AccountNumber.parse(_state.value.entry) ?: return
        run(AccountActivity.SigningIn) { repository.signIn(number); finish(isNew = false) }
    }

    private suspend fun signOut(removesItems: Boolean) {
        if (removesItems) syncEngine.sync()
        repository.signOut()
        if (removesItems) syncEngine.removeFromDevice()
    }

    private fun run(activity: AccountActivity, block: suspend () -> Unit) {
        if (_state.value.isBusy) return
        _state.update { it.copy(activity = activity, error = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: AccountException) {
                _state.update { it.copy(error = e.error) }
            }
            _state.update { it.copy(activity = null) }
        }
    }

    private fun finish(isNew: Boolean) = _state.update { it.copy(entry = "", isNew = isNew) }
}

private val SYNC_FINISHED_HOLD = 1.seconds
