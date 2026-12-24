package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import studio.gooofy.arclight.features.settings.presentation.ArclightLinks
import studio.gooofy.arclight.ui.components.BusyDial
import studio.gooofy.arclight.ui.components.LoadingDial
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.WindowTier
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import studio.gooofy.arclight.features.pro.presentation.priceUnit
import studio.gooofy.arclight.features.pro.presentation.saveLabel
import studio.gooofy.arclight.features.pro.presentation.text
import studio.gooofy.arclight.features.pro.presentation.title
import studio.gooofy.arclight.ui.components.AppTile
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val PaywallMaxWidth = 520.dp
private val TabletPaywallWidth = 860.dp
private val PerksWidth = 360.dp
private val PerksGlowRadius = 420.dp

@Composable
fun PaywallScreen(
    viewModel: PaywallViewModel,
    isPro: Boolean,
    onClose: () -> Unit,
    onEnterAccount: (() -> Unit)?,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { if (it == PaywallEffect.Unlocked) onClose() }
    }
    LaunchedEffect(isPro) { if (isPro) onClose() }
    val window = LocalWindowLayout.current
    val purchase: @Composable () -> Unit = { Purchase(state, onEnterAccount, viewModel::onAction) }
    if (window.tier >= WindowTier.Medium && window.isLandscape) {
        SideBySidePaywall(onClose, contentPadding, purchase)
    } else {
        StackedPaywall(onClose, contentPadding, purchase)
    }
}

@Composable
private fun StackedPaywall(onClose: () -> Unit, contentPadding: PaddingValues, purchase: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = PaywallMaxWidth).fillMaxWidth().padding(horizontal = ArclightSpace.l, vertical = ArclightSpace.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CloseButton(onClose)
            PaywallHeader(isCentered = true)
            FeatureList(Modifier.padding(top = ArclightSpace.xl).padding(horizontal = ArclightSpace.xs))
            Box(Modifier.padding(top = ArclightSpace.xl)) { purchase() }
        }
    }
}

@Composable
private fun SideBySidePaywall(onClose: () -> Unit, contentPadding: PaddingValues, purchase: @Composable () -> Unit) {
    val colors = ArclightTheme.colors
    val shape = RoundedCornerShape(ArclightRadius.xl)
    val glowRadius = with(LocalDensity.current) { PerksGlowRadius.toPx() }
    Box(Modifier.fillMaxSize().padding(contentPadding).verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .padding(ArclightSpace.xl)
                .widthIn(max = TabletPaywallWidth)
                .clip(shape)
                .background(colors.bg)
                .border(1.dp, colors.line, shape)
                .height(IntrinsicSize.Min),
        ) {
            Column(
                Modifier
                    .width(PerksWidth)
                    .fillMaxHeight()
                    .background(Brush.radialGradient(listOf(colors.accent.copy(alpha = 0.3f), Color.Transparent), center = Offset.Zero, radius = glowRadius))
                    .padding(horizontal = 36.dp, vertical = 40.dp),
            ) {
                PaywallHeader(isCentered = false)
                FeatureList(Modifier.padding(top = ArclightSpace.xl))
            }
            Column(Modifier.weight(1f).padding(start = 36.dp, end = 36.dp, top = 40.dp, bottom = 34.dp)) {
                CloseButton(onClose)
                Box(Modifier.padding(top = ArclightSpace.l)) { purchase() }
            }
        }
    }
}

@Composable
private fun CloseButton(onClose: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { CircleButton(ArclightIcons.X, "Close", onClose) }
}

@Composable
private fun Purchase(state: PaywallState, onEnterAccount: (() -> Unit)?, onAction: (PaywallAction) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Plans(state, Modifier) { onAction(PaywallAction.Select(it.period)) }
        state.message?.let {
            Text(it.text, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.accent, modifier = Modifier.padding(top = ArclightSpace.xs))
        }
        PaywallActions(state, onEnterAccount, onAction)
    }
}

@Composable
private fun PaywallHeader(isCentered: Boolean) {
    Column(horizontalAlignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start) {
        AppTile(if (isCentered) 84.dp else 80.dp)
        Text(PaywallCopy.TITLE, style = ArclightTheme.typography.largeTitle, modifier = Modifier.padding(top = ArclightSpace.l))
        Text(
            PaywallCopy.SUBTITLE,
            style = ArclightTheme.typography.body,
            color = ArclightTheme.colors.muted,
            textAlign = if (isCentered) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.padding(horizontal = if (isCentered) ArclightSpace.s else 0.dp).padding(top = 6.dp),
        )
    }
}

@Composable
private fun FeatureList(modifier: Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        PaywallCopy.features.forEach { feature ->
            Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s), verticalAlignment = Alignment.CenterVertically) {
                Icon(ArclightIcons.CheckCircle, contentDescription = null, tint = ArclightTheme.colors.accent, modifier = Modifier.size(18.dp))
                Text(feature, style = ArclightTheme.typography.body)
            }
        }
    }
}

@Composable
private fun Plans(state: PaywallState, modifier: Modifier, onSelect: (StorePlan) -> Unit) {
    if (state.activity == PaywallActivity.Loading && state.plans.isEmpty()) {
        LoadingDial(modifier.height(120.dp))
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.plans.forEach { plan ->
            PlanOption(plan, state.saveLabel(plan), isSelected = plan.period == state.selected) { onSelect(plan) }
        }
    }
}

@Composable
private fun PlanOption(plan: StorePlan, save: String?, isSelected: Boolean, onSelect: () -> Unit) {
    val colors = ArclightTheme.colors
    val typography = ArclightTheme.typography
    val shape = RoundedCornerShape(ArclightRadius.l)
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, shape)
            .border(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.accent else colors.line, shape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = ArclightSpace.l, vertical = ArclightSpace.m),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioMark(isSelected)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(plan.title, style = typography.bodyStrong.copy(fontWeight = FontWeight.Bold))
                save?.let { SaveBadge(it) }
            }
            Text(plan.detail, style = typography.secondary, color = colors.muted)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(plan.price, style = typography.bodyStrong.copy(fontWeight = FontWeight.Bold))
            Text(plan.priceUnit, style = typography.caption, color = colors.muted)
        }
    }
}

@Composable
private fun RadioMark(isSelected: Boolean) {
    val colors = ArclightTheme.colors
    Box(
        Modifier.size(22.dp).border(2.dp, if (isSelected) colors.accent else colors.muted, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (isSelected) Box(Modifier.size(10.dp).background(colors.accent, CircleShape))
    }
}

@Composable
private fun SaveBadge(text: String) {
    val colors = ArclightTheme.colors
    Text(
        text.uppercase(),
        style = ArclightTheme.typography.caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold),
        color = colors.onAccent,
        modifier = Modifier.background(colors.accent, CircleShape).padding(horizontal = ArclightSpace.xs, vertical = 3.dp),
    )
}

@Composable
private fun PaywallActions(state: PaywallState, onEnterAccount: (() -> Unit)?, onAction: (PaywallAction) -> Unit) {
    val colors = ArclightTheme.colors
    Column(
        Modifier.padding(top = ArclightSpace.l),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (state.plans.isEmpty() && state.activity == null) {
            ArclightButton(PaywallCopy.RETRY, onClick = { onAction(PaywallAction.Retry) }, modifier = Modifier.fillMaxWidth())
        } else {
            ArclightButton(
                state.buttonLabel,
                onClick = { onAction(PaywallAction.Purchase) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isBusy && state.selectedPlan != null,
                isLoading = state.activity == PaywallActivity.Purchasing,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
            onEnterAccount?.let { LinkText(PaywallCopy.ENTER_ACCOUNT, colors.accent, FontWeight.SemiBold, onClick = it) }
            if (state.activity == PaywallActivity.Restoring) {
                BusyDial(PaywallCopy.RESTORE, colors.muted)
            } else {
                LinkText(PaywallCopy.RESTORE, colors.muted, enabled = !state.isBusy) { onAction(PaywallAction.Restore) }
            }
        }
        if (onEnterAccount != null) FinePrint(PaywallCopy.ACCOUNT_HINT)
        FinePrint(PaywallCopy.RENEWAL_NOTE)
        LegalLinks()
    }
}

@Composable
private fun FinePrint(text: String) {
    Text(text, style = ArclightTheme.typography.caption, color = ArclightTheme.colors.muted, textAlign = TextAlign.Center)
}

@Composable
private fun LegalLinks() {
    val uriHandler = LocalUriHandler.current
    val colors = ArclightTheme.colors
    val style = ArclightTheme.typography.caption
    Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
        LinkText(PaywallCopy.TERMS, colors.muted, style = style) { uriHandler.openUri(ArclightLinks.TERMS) }
        LinkText(PaywallCopy.PRIVACY, colors.muted, style = style) { uriHandler.openUri(ArclightLinks.PRIVACY) }
    }
}

@Composable
private fun LinkText(
    text: String,
    color: Color,
    weight: FontWeight? = null,
    style: TextStyle = ArclightTheme.typography.secondary,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Text(
        text,
        style = style.copy(fontWeight = weight ?: style.fontWeight),
        color = color,
        modifier = Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    )
}
