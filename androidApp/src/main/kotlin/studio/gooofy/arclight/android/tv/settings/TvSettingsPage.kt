package studio.gooofy.arclight.android.tv.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.android.tv.TvChevron
import studio.gooofy.arclight.android.tv.TvChoice
import studio.gooofy.arclight.android.tv.TvChoicePanel
import studio.gooofy.arclight.android.tv.TvFocusMemory
import studio.gooofy.arclight.android.tv.TvLabel
import studio.gooofy.arclight.android.tv.TvListRow
import studio.gooofy.arclight.android.tv.TvQrPanel
import studio.gooofy.arclight.android.tv.TvSpace
import studio.gooofy.arclight.android.tv.TvText
import studio.gooofy.arclight.android.tv.rememberEntry
import studio.gooofy.arclight.android.tv.rememberTvFocus
import studio.gooofy.arclight.android.tv.remembered
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val TitleTop = 31.dp
internal val RowHeight = 42.dp
private val GroupGap = 16.dp
private val SwitchWidth = 39.dp
private val SwitchHeight = 23.dp
private const val SUBTITLE_LINES = 2

@Stable
class TvSettingsPane {
    var isInside by mutableStateOf(false)
}

val LocalTvSettingsPane = staticCompositionLocalOf { TvSettingsPane() }
private val LocalPageFocus = compositionLocalOf<TvFocusMemory?> { null }

@Composable
fun SettingsPage(title: String, pinned: @Composable ColumnScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    val pane = LocalTvSettingsPane.current
    val memory = rememberTvFocus()
    val first = rememberEntry()
    val enter = { memory.entry.requestFocus() || first.requestFocus() }
    LaunchedEffect(Unit) { if (pane.isInside) enter() }
    Column(Modifier.fillMaxSize().focusProperties { onEnter = { enter() } }.focusGroup()) {
        Text(title, Modifier.padding(start = TvSpace.ring, top = TitleTop, end = 90.dp), style = TvText.episode, maxLines = 1, overflow = TextOverflow.Ellipsis)
        pinned()
        CompositionLocalProvider(LocalPageFocus provides memory) {
            Column(
                Modifier
                    .padding(top = 6.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .focusRequester(first)
                    .focusGroup()
                    .padding(start = TvSpace.ring, top = 8.dp, end = TvSpace.ring, bottom = TvSpace.top),
                Arrangement.spacedBy(GroupGap),
                content = content,
            )
        }
    }
}

@Composable
fun SettingsGroup(header: String? = null, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column {
        header?.let { TvLabel(it, Modifier.padding(start = 15.dp, bottom = 4.dp)) }
        Column(Modifier.fillMaxWidth().background(ArclightTheme.colors.surface, RoundedCornerShape(ArclightRadius.s)), content = content)
        footer?.let { SettingsNote(it, Modifier.padding(start = 15.dp, top = 8.dp)) }
    }
}

@Composable
fun SettingsNote(text: String, modifier: Modifier = Modifier, isError: Boolean = false) =
    Text(text, modifier, style = TvText.detail, color = if (isError) ArclightTheme.colors.accent else ArclightTheme.colors.muted)

@Composable
fun SettingRow(
    title: String,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    icon: ImageVector? = null,
    isSelected: Boolean = false,
    enabled: Boolean = true,
    opens: Boolean = false,
    focusKey: String = title,
    trailing: @Composable (tint: Color) -> Unit = {},
    leading: @Composable () -> Unit = {},
) {
    TvListRow(
        title,
        onClick = { if (enabled) onClick() },
        modifier.fillMaxWidth().remembersFocus(focusKey),
        subtitle,
        isSelected,
        enabled,
        icon,
        container = Color.Transparent,
        minHeight = RowHeight,
        subtitleLines = SUBTITLE_LINES,
        trailing = { tint ->
            value?.let { Text(it, style = TvText.cardTitle.copy(fontWeight = FontWeight.Normal), color = tint, maxLines = 1) }
            trailing(tint)
            if (opens) TvChevron(tint)
        },
        leading = leading,
    )
}

@Composable
fun Modifier.remembersFocus(key: String): Modifier = LocalPageFocus.current?.let { remembered(it, key) } ?: this

@Composable
fun SwitchRow(title: String, isOn: Boolean, onChange: (Boolean) -> Unit, subtitle: String? = null, icon: ImageVector? = null, enabled: Boolean = true) {
    SettingRow(
        title,
        { onChange(!isOn) },
        Modifier.semantics { toggleableState = ToggleableState(isOn) },
        subtitle,
        icon = icon,
        enabled = enabled,
        trailing = { tint -> Switch(isOn, isFocused = tint == ArclightTheme.colors.onAccent) },
    )
}

@Composable
private fun Switch(isOn: Boolean, isFocused: Boolean) {
    val colors = ArclightTheme.colors
    val track = if (isOn) { if (isFocused) colors.onAccent else colors.accent } else if (isFocused) colors.onAccent.copy(alpha = 0.35f) else colors.raised
    Box(Modifier.size(SwitchWidth, SwitchHeight).background(track, CircleShape).padding(3.dp), contentAlignment = if (isOn) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(Modifier.fillMaxHeight().aspectRatio(1f).background(Color.White, CircleShape))
    }
}

@Composable
fun <T> ChoiceRow(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    value: String = label(selected),
    note: String? = null,
    focusKey: String = title,
    detail: (T) -> String? = { null },
    onSelect: (T) -> Unit,
) {
    var isOpen by remember { mutableStateOf(false) }
    SettingRow(title, { isOpen = true }, subtitle = subtitle, value = value, icon = icon, focusKey = focusKey)
    if (isOpen) {
        TvChoicePanel(title, options.map { TvChoice(label(it), detail(it), isSelected = it == selected) }, { isOpen = false }, note) { index ->
            isOpen = false
            onSelect(options[index])
        }
    }
}

@Composable
fun DangerRow(title: String, question: String, message: String, confirm: String, enabled: Boolean = true, value: String? = null, onConfirm: () -> Unit) {
    var asks by remember { mutableStateOf(false) }
    SettingRow(title, { asks = true }, value = value, enabled = enabled)
    if (asks) {
        ConfirmPanel(question, message, listOf(confirm), { asks = false }) {
            asks = false
            onConfirm()
        }
    }
}

@Composable
fun ConfirmPanel(question: String, message: String, answers: List<String>, onClose: () -> Unit, cancel: String = "Cancel", onAnswer: (Int) -> Unit) {
    TvChoicePanel(question, listOf(TvChoice(cancel)) + answers.map { TvChoice(it) }, onClose, message) { index ->
        if (index == 0) onClose() else onAnswer(index - 1)
    }
}

@Composable
fun LinkRow(title: String, url: String, subtitle: String? = null, icon: ImageVector? = null) {
    var isOpen by remember { mutableStateOf(false) }
    SettingRow(title, { isOpen = true }, subtitle = subtitle, icon = icon, opens = true)
    if (isOpen) TvQrPanel(title, url) { isOpen = false }
}
