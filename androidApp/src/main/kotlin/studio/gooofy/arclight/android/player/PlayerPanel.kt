package studio.gooofy.arclight.android.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.gooofy.arclight.features.playback.domain.SyncOffsets
import studio.gooofy.arclight.ui.components.ArclightToggle
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

val PanelShape = RoundedCornerShape(30.dp)
val PanelInset = 14.dp
private val PanelSideWidth = 340.dp
private val PanelSheetHeight = 470.dp
private val RowInset = 22.dp

@Composable
fun PlayerPanel(
    title: String,
    isSheet: Boolean,
    onClose: () -> Unit,
    footer: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val size = if (isSheet) Modifier.fillMaxWidth().heightIn(max = PanelSheetHeight) else Modifier.width(PanelSideWidth).fillMaxHeight()
    Column(Modifier.padding(PanelInset).then(size).panelSurface()) {
        PanelHeader(title, onClose)
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = ArclightSpace.s), content = content)
        footer()
    }
}

@Composable
fun Modifier.panelSurface(): Modifier {
    val colors = ArclightTheme.colors
    return clip(PanelShape)
        .background(colors.surface.copy(alpha = 0.94f))
        .border(1.dp, colors.line, PanelShape)
}

@Composable
private fun PanelHeader(title: String, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = RowInset, end = ArclightSpace.s, top = ArclightSpace.m, bottom = ArclightSpace.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = ArclightTheme.typography.section, color = ArclightTheme.colors.text, modifier = Modifier.weight(1f))
        PanelCloseButton(onClose)
    }
}

@Composable
fun PanelCloseButton(onClose: () -> Unit) {
    Box(Modifier.size(36.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose), contentAlignment = Alignment.Center) {
        Icon(ArclightIcons.X, contentDescription = "Close", tint = ArclightTheme.colors.text, modifier = Modifier.size(20.dp).alpha(0.7f))
    }
}

@Composable
fun PanelOptionRow(title: String, isSelected: Boolean, onClick: () -> Unit, tag: String? = null, isEnabled: Boolean = true) {
    val colors = ArclightTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (isEnabled) 1f else 0.45f)
            .selectable(selected = isSelected, enabled = isEnabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = RowInset, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ArclightIcons.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp).alpha(if (isSelected) 1f else 0f))
        Text(title, style = ArclightTheme.typography.bodyStrong, color = if (isSelected) colors.accent else colors.text, modifier = Modifier.weight(1f))
        tag?.let { PanelTag(it) }
    }
}

@Composable
fun PanelTag(text: String) {
    val colors = ArclightTheme.colors
    Text(
        text,
        style = ArclightTheme.typography.caption.copy(fontWeight = FontWeight.ExtraBold),
        color = colors.accent,
        modifier = Modifier.clip(CircleShape).background(colors.accent.copy(alpha = 0.22f)).padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

@Composable
fun PanelSectionHeader(title: String) {
    Text(
        title.uppercase(),
        style = ArclightTheme.typography.caption.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
        color = ArclightTheme.colors.muted,
        modifier = Modifier.padding(start = RowInset, end = RowInset, top = ArclightSpace.s, bottom = ArclightSpace.xxs),
    )
}

@Composable
fun PanelNavigationRow(title: String, value: String?, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = RowInset, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = ArclightTheme.typography.bodyStrong, color = colors.text, modifier = Modifier.weight(1f))
        value?.let { Text(it, style = ArclightTheme.typography.secondary, color = colors.muted, maxLines = 1) }
        Icon(ArclightIcons.Chev, contentDescription = null, tint = colors.muted, modifier = Modifier.size(15.dp))
    }
}

@Composable
fun PanelToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = RowInset, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = ArclightTheme.typography.bodyStrong, color = ArclightTheme.colors.text, modifier = Modifier.weight(1f))
        ArclightToggle(checked, onCheckedChange)
    }
}

@Composable
fun <T> PanelChoiceRow(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = RowInset, vertical = ArclightSpace.xs), verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        Text(title, style = ArclightTheme.typography.bodyStrong, color = ArclightTheme.colors.text)
        SegmentedControl(options, selected, onSelect)
    }
}

@Composable
fun PanelFooter(content: @Composable () -> Unit) {
    HorizontalDivider(color = ArclightTheme.colors.line)
    Box(Modifier.fillMaxWidth().padding(horizontal = RowInset, vertical = ArclightSpace.s)) {
        CompositionLocalProvider(LocalContentColor provides ArclightTheme.colors.text, content = content)
    }
}

@Composable
fun PanelSyncFooter(sync: SyncControl) {
    PanelFooter {
        Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s), verticalAlignment = Alignment.CenterVertically) {
            Text(sync.title, style = ArclightTheme.typography.body, color = ArclightTheme.colors.text)
            Spacer(Modifier.weight(1f))
            StepButton("−", "Earlier") { sync.onAdjust(-1) }
            Text(
                SyncOffsets.label(sync.seconds),
                style = ArclightTheme.typography.bodyStrong.copy(fontFeatureSettings = "tnum"),
                color = ArclightTheme.colors.text,
                modifier = Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = sync.onReset).padding(ArclightSpace.xxs),
            )
            StepButton("+", "Later") { sync.onAdjust(1) }
        }
    }
}

@Composable
private fun StepButton(symbol: String, description: String, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Box(
        Modifier.size(32.dp).clip(CircleShape).background(colors.raised).clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = ArclightTheme.typography.bodyStrong, color = colors.text)
    }
}
