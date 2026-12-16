package studio.gooofy.arclight.features.account.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.features.account.domain.Account
import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountException
import studio.gooofy.arclight.features.account.domain.AccountNumber
import studio.gooofy.arclight.features.account.domain.AccountRepository

enum class AccountActivity { Creating, SigningIn, SigningOut }

data class AccountState(
    val isAvailable: Boolean,
    val account: Account? = null,
    val entry: String = "",
    val activity: AccountActivity? = null,
    val error: AccountError? = null,
    val isNew: Boolean = false,
) {
    val isBusy: Boolean get() = activity != null
    val canSignIn: Boolean get() = !isBusy && AccountNumber.parse(entry) != null
}

sealed interface AccountAction {
    data object Create : AccountAction
    data class EntryChanged(val text: String) : AccountAction
    data object SignIn : AccountAction
    data object SignOut : AccountAction
}

class AccountViewModel(private val repository: AccountRepository) : ViewModel() {
    private val _state = MutableStateFlow(AccountState(repository.isAvailable, repository.account.value))

    val state: StateFlow<AccountState> = _state.asStateFlow()

    init {
        viewModelScope.launch { repository.account.collect { account -> _state.update { it.copy(account = account) } } }
    }

    fun onAction(action: AccountAction) {
        when (action) {
            AccountAction.Create -> run(AccountActivity.Creating) { repository.create(); finish(isNew = true) }
            is AccountAction.EntryChanged -> _state.update { it.copy(entry = action.text, error = null) }
            AccountAction.SignIn -> signIn()
            AccountAction.SignOut -> run(AccountActivity.SigningOut) { repository.signOut(); finish(isNew = false) }
        }
    }

    private fun signIn() {
        val number = AccountNumber.parse(_state.value.entry) ?: return
        run(AccountActivity.SigningIn) { repository.signIn(number); finish(isNew = false) }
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
