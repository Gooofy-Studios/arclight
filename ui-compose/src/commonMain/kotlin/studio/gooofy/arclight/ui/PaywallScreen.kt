package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.pro.domain.StorePlan
import studio.gooofy.arclight.features.pro.presentation.PaywallAction
import studio.gooofy.arclight.features.pro.presentation.PaywallActivity
import studio.gooofy.arclight.features.pro.presentation.PaywallCopy
import studio.gooofy.arclight.features.pro.presentation.PaywallEffect
import studio.gooofy.arclight.features.pro.presentation.PaywallState
import studio.gooofy.arclight.features.pro.presentation.PaywallViewModel
import studio.gooofy.arclight.features.pro.presentation.buttonLabel
import studio.gooofy.arclight.features.pro.presentation.detail
import studio.gooofy.arclight.features.pro.presentation.priceLabel
import studio.gooofy.arclight.features.pro.presentation.text
import studio.gooofy.arclight.features.pro.presentation.title
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun PaywallScreen(viewModel: PaywallViewModel, onClose: () -> Unit, contentPadding: PaddingValues) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { if (it == PaywallEffect.Unlocked) onClose() }
    }
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = FormMaxWidth).fillMaxWidth().padding(horizontal = ArclightSpace.xl + 2.dp, vertical = ArclightSpace.xl),
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.l),
        ) {
            CircleButton(ArclightIcons.X, "Close", onClose)
            Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
                Text(PaywallCopy.TITLE, style = ArclightTheme.typography.largeTitle)
                Text(PaywallCopy.SUBTITLE, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted)
            }
            FeatureList()
            Plans(state) { viewModel.onAction(PaywallAction.Select(it.period)) }
            state.message?.let { Text(it.text, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.accent) }
            PaywallActions(state, viewModel::onAction)
        }
    }
}

@Composable
private fun FeatureList() {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        PaywallCopy.features.forEach { feature ->
            Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s), verticalAlignment = Alignment.CenterVertically) {
                Icon(ArclightIcons.Check, contentDescription = null, tint = ArclightTheme.colors.accent, modifier = Modifier.size(18.dp))
                Text(feature, style = ArclightTheme.typography.bodyStrong)
            }
        }
    }
}

@Composable
private fun Plans(state: PaywallState, onSelect: (StorePlan) -> Unit) {
    if (state.activity == PaywallActivity.Loading && state.plans.isEmpty()) {
        Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ArclightTheme.colors.accent)
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        state.plans.forEach { plan -> PlanOption(plan, isSelected = plan.period == state.selected) { onSelect(plan) } }
    }
}

@Composable
private fun PlanOption(plan: StorePlan, isSelected: Boolean, onSelect: () -> Unit) {
    val colors = ArclightTheme.colors
    val shape = RoundedCornerShape(ArclightRadius.l)
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, shape)
            .border(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.accent else colors.line, shape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = ArclightSpace.l, vertical = ArclightSpace.m),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(plan.title, style = ArclightTheme.typography.bodyStrong)
            plan.detail?.let { Text(it, style = ArclightTheme.typography.secondary, color = colors.muted) }
        }
        Text(plan.priceLabel, style = ArclightTheme.typography.bodyStrong)
    }
}

@Composable
private fun PaywallActions(state: PaywallState, onAction: (PaywallAction) -> Unit) {
    Column(Modifier.padding(top = ArclightSpace.xs), verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        if (state.plans.isEmpty() && state.activity == null) {
            ArclightButton(PaywallCopy.RETRY, onClick = { onAction(PaywallAction.Retry) }, modifier = Modifier.fillMaxWidth())
        } else {
            ArclightButton(
                state.buttonLabel,
                onClick = { onAction(PaywallAction.Purchase) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isBusy && state.selectedPlan != null,
            )
        }
        ArclightButton(
            PaywallCopy.RESTORE,
            onClick = { onAction(PaywallAction.Restore) },
            modifier = Modifier.fillMaxWidth(),
            style = ButtonStyle.Ghost,
            enabled = !state.isBusy,
        )
        Text(
            PaywallCopy.RENEWAL_NOTE,
            style = ArclightTheme.typography.caption,
            color = ArclightTheme.colors.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
