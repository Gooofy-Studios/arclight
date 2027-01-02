package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.android.tv.settings.TvAccountNumberPanel
import studio.gooofy.arclight.features.account.presentation.AccountAction
import studio.gooofy.arclight.features.account.presentation.AccountState
import studio.gooofy.arclight.features.account.presentation.message
import studio.gooofy.arclight.features.account.presentation.title
import studio.gooofy.arclight.features.pro.domain.StorePlan
import studio.gooofy.arclight.features.pro.presentation.PaywallAction
import studio.gooofy.arclight.features.pro.presentation.PaywallActivity
import studio.gooofy.arclight.features.pro.presentation.PaywallCopy
import studio.gooofy.arclight.features.pro.presentation.PaywallEffect
import studio.gooofy.arclight.features.pro.presentation.PaywallState
import studio.gooofy.arclight.features.pro.presentation.PaywallViewModel
import studio.gooofy.arclight.features.pro.presentation.buttonLabel
import studio.gooofy.arclight.features.pro.presentation.detail
import studio.gooofy.arclight.features.pro.presentation.priceUnit
import studio.gooofy.arclight.features.pro.presentation.saveLabel
import studio.gooofy.arclight.features.pro.presentation.text
import studio.gooofy.arclight.features.pro.presentation.title
import studio.gooofy.arclight.features.settings.presentation.ArclightLinks
import studio.gooofy.arclight.ui.components.Wordmark
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val PerksWidth = 360.dp
private val PlansWidth = 400.dp

@Composable
fun TvPaywallScreen(viewModel: PaywallViewModel, isPro: Boolean, account: AccountState, onAccount: (AccountAction) -> Unit, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val entry = rememberEntry()
    var entersNumber by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel) { viewModel.effects.collect { if (it == PaywallEffect.Unlocked) onClose() } }
    LaunchedEffect(isPro) { if (isPro) onClose() }
    TvPage(entry) {
        Perks(Modifier.align(Alignment.CenterStart).padding(start = TvSpace.content).width(PerksWidth))
        Column(Modifier.align(Alignment.CenterEnd).padding(end = TvSpace.content).width(PlansWidth), Arrangement.spacedBy(10.dp)) {
            if (state.activity == PaywallActivity.Loading && state.plans.isEmpty()) TvLoading(entry, Modifier.fillMaxWidth().height(160.dp))
            state.plans.forEach { plan -> PlanRow(state, plan, Modifier.entersAt(entry, plan.period == state.selected)) { viewModel.onAction(PaywallAction.Select(plan.period)) } }
            state.message?.let { Text(it.text, style = TvText.detail, color = ArclightTheme.colors.accent) }
            if (state.plans.isEmpty()) {
                if (!state.isBusy) TvButton(PaywallCopy.RETRY, { viewModel.onAction(PaywallAction.Retry) }, Modifier.fillMaxWidth().entersAt(entry))
            } else {
                TvButton(
                    state.buttonLabel,
                    { viewModel.onAction(PaywallAction.Purchase) },
                    Modifier.padding(top = 8.dp).fillMaxWidth(),
                    enabled = !state.isBusy && state.selectedPlan != null,
                    isLoading = state.activity == PaywallActivity.Purchasing,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (account.isAvailable && account.account == null) TvButton(PaywallCopy.ENTER_ACCOUNT, { entersNumber = true }, isPrimary = false)
                TvButton(PaywallCopy.RESTORE, { viewModel.onAction(PaywallAction.Restore) }, isPrimary = false, enabled = !state.isBusy, isLoading = state.activity == PaywallActivity.Restoring)
            }
            Text(
                "${PaywallCopy.RENEWAL_NOTE} ${PaywallCopy.TERMS}: ${ArclightLinks.TERMS.substringAfter("://")}. ${PaywallCopy.PRIVACY}: ${ArclightLinks.PRIVACY.substringAfter("://")}.",
                style = TvText.detail,
                color = ArclightTheme.colors.muted,
            )
        }
    }
    if (entersNumber) TvAccountNumberPanel(account, onAccount) { entersNumber = false }
}

@Composable
private fun Perks(modifier: Modifier) {
    Column(modifier, Arrangement.spacedBy(12.dp)) {
        Wordmark(height = 34.dp)
        TvHeading(PaywallCopy.TITLE, PaywallCopy.SUBTITLE, Modifier.padding(top = 10.dp, bottom = 8.dp))
        PaywallCopy.features.forEach { feature ->
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(ArclightIcons.CheckCircle, contentDescription = null, Modifier.size(16.dp), tint = ArclightTheme.colors.accent)
                Text(feature, style = TvText.overview)
            }
        }
    }
}

@Composable
private fun PlanRow(state: PaywallState, plan: StorePlan, modifier: Modifier, onSelect: () -> Unit) {
    TvListRow(
        listOfNotNull(plan.title, state.saveLabel(plan)).joinToString(", "),
        onSelect,
        modifier.fillMaxWidth(),
        plan.detail,
        isSelected = plan.period == state.selected,
        trailing = { tint -> Text("${plan.price} ${plan.priceUnit}", style = TvText.cardTitle, color = tint) },
    )
}
