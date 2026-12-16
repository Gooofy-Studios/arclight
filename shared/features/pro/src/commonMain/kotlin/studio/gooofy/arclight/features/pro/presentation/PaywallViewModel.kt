package studio.gooofy.arclight.features.pro.presentation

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
import studio.gooofy.arclight.features.pro.domain.PlanPeriod
import studio.gooofy.arclight.features.pro.domain.PlansResult
import studio.gooofy.arclight.features.pro.domain.ProRepository
import studio.gooofy.arclight.features.pro.domain.PurchaseResult
import studio.gooofy.arclight.features.pro.domain.RestoreResult
import studio.gooofy.arclight.features.pro.domain.StoreError
import studio.gooofy.arclight.features.pro.domain.StorePlan

enum class PaywallActivity { Loading, Purchasing, Restoring }

sealed interface PaywallMessage {
    data class Failed(val error: StoreError) : PaywallMessage
    data object Pending : PaywallMessage
    data object NothingToRestore : PaywallMessage
}

data class PaywallState(
    val plans: List<StorePlan> = emptyList(),
    val selected: PlanPeriod = PlanPeriod.Yearly,
    val activity: PaywallActivity? = PaywallActivity.Loading,
    val message: PaywallMessage? = null,
) {
    val selectedPlan: StorePlan? get() = plans.firstOrNull { it.period == selected }
    val isBusy: Boolean get() = activity != null
}

sealed interface PaywallAction {
    data class Select(val period: PlanPeriod) : PaywallAction
    data object Purchase : PaywallAction
    data object Restore : PaywallAction
    data object Retry : PaywallAction
}

sealed interface PaywallEffect {
    data object Unlocked : PaywallEffect
}

class PaywallViewModel(private val repository: ProRepository) : ViewModel() {
    private val _state = MutableStateFlow(PaywallState())
    private val _effects = Channel<PaywallEffect>(Channel.BUFFERED)

    val state: StateFlow<PaywallState> = _state.asStateFlow()
    val effects: Flow<PaywallEffect> = _effects.receiveAsFlow()

    init {
        load()
    }

    fun onAction(action: PaywallAction) {
        when (action) {
            is PaywallAction.Select -> _state.update { it.copy(selected = action.period, message = null) }
            PaywallAction.Purchase -> purchase()
            PaywallAction.Restore -> restore()
            PaywallAction.Retry -> load()
        }
    }

    private fun load() = run(PaywallActivity.Loading) {
        when (val result = repository.plans()) {
            is PlansResult.Loaded -> showPlans(result.plans)
            is PlansResult.Failed -> show(PaywallMessage.Failed(result.error))
        }
    }

    private fun purchase() {
        val plan = _state.value.selectedPlan ?: return
        run(PaywallActivity.Purchasing) {
            when (val result = repository.purchase(plan.period)) {
                is PurchaseResult.Purchased -> _effects.send(PaywallEffect.Unlocked)
                PurchaseResult.Cancelled -> Unit
                PurchaseResult.Pending -> show(PaywallMessage.Pending)
                is PurchaseResult.Failed -> show(PaywallMessage.Failed(result.error))
            }
        }
    }

    private fun restore() = run(PaywallActivity.Restoring) {
        when (val result = repository.restore()) {
            is RestoreResult.Restored -> if (result.status.isActive) _effects.send(PaywallEffect.Unlocked) else show(PaywallMessage.NothingToRestore)
            is RestoreResult.Failed -> show(PaywallMessage.Failed(result.error))
        }
    }

    private fun run(activity: PaywallActivity, block: suspend () -> Unit) {
        if (_state.value.isBusy && activity != PaywallActivity.Loading) return
        _state.update { it.copy(activity = activity, message = null) }
        viewModelScope.launch {
            block()
            _state.update { it.copy(activity = null) }
        }
    }

    private fun showPlans(plans: List<StorePlan>) {
        val sorted = plans.sortedBy { it.period.ordinal }
        _state.update { state ->
            val selected = state.selected.takeIf { period -> sorted.any { it.period == period } } ?: sorted.firstOrNull()?.period ?: state.selected
            state.copy(plans = sorted, selected = selected)
        }
    }

    private fun show(message: PaywallMessage) = _state.update { it.copy(message = message) }
}
