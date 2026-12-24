package studio.gooofy.arclight.features.account.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountException
import studio.gooofy.arclight.features.account.domain.AccountRepository
import studio.gooofy.arclight.features.account.domain.SyncEngine

enum class WelcomeStep { Start, SignIn, Fetching, Stuck }

enum class WelcomeProblem { NeedsPro, NoServers, ServersUnreachable, Offline, Unknown }

data class WelcomeState(
    val offersSignIn: Boolean,
    val step: WelcomeStep = WelcomeStep.Start,
    val problem: WelcomeProblem? = null,
    val hasServers: Boolean = false,
)

sealed interface WelcomeAction {
    data object EnterNumber : WelcomeAction
    data object Back : WelcomeAction
    data object Retry : WelcomeAction
}

class WelcomeViewModel(
    private val accounts: AccountRepository,
    private val syncEngine: SyncEngine,
    private val sessions: SessionStore,
    private val pro: ProAccess,
) : ViewModel() {
    private val _state = MutableStateFlow(WelcomeState(offersSignIn = accounts.isAvailable))
    private var fetching: Job? = null

    val state: StateFlow<WelcomeState> = _state.asStateFlow()

    init {
        viewModelScope.launch { sessions.sessions.collect { servers -> _state.update { it.copy(hasServers = servers.isNotEmpty()) } } }
        viewModelScope.launch { accounts.account.map { it?.userId }.distinctUntilChanged().collect { if (it != null) fetch() else startOver() } }
        viewModelScope.launch { pro.isPro.distinctUntilChanged().drop(1).filter { it }.collect { fetchAfterUpgrade() } }
    }

    fun onAction(action: WelcomeAction) {
        when (action) {
            WelcomeAction.EnterNumber -> show(WelcomeStep.SignIn)
            WelcomeAction.Back -> show(WelcomeStep.Start)
            WelcomeAction.Retry -> fetch()
        }
    }

    private fun fetchAfterUpgrade() {
        if (_state.value.problem == WelcomeProblem.NeedsPro) fetch()
    }

    private fun startOver() {
        if (fetching == null) return
        fetching?.cancel()
        show(WelcomeStep.Start)
    }

    private fun fetch() {
        fetching?.cancel()
        show(WelcomeStep.Fetching)
        fetching = viewModelScope.launch {
            val problem = try {
                if (syncEngine.fetchServers()) WelcomeProblem.ServersUnreachable else WelcomeProblem.NoServers
            } catch (e: AccountException) {
                e.error.problem
            }
            if (sessions.sessions.value.isEmpty()) show(WelcomeStep.Stuck, problem)
        }
    }

    private fun show(step: WelcomeStep, problem: WelcomeProblem? = null) = _state.update { it.copy(step = step, problem = problem) }
}

private val AccountError.problem: WelcomeProblem
    get() = when (this) {
        AccountError.NeedsPro -> WelcomeProblem.NeedsPro
        AccountError.Network -> WelcomeProblem.Offline
        else -> WelcomeProblem.Unknown
    }
