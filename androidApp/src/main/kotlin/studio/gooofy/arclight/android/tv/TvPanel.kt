package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val PanelWidth = 360.dp
private val PanelStart = 28.dp
private val PanelEnd = 36.dp
private const val PANEL_LIFT = 0.4f
private const val CHOICES_ABOVE_SELECTED = 3

val TvPanelContentWidth = PanelWidth - PanelStart - PanelEnd

data class TvChoice(
    val title: String,
    val subtitle: String? = null,
    val icon: ImageVector? = null,
    val isSelected: Boolean = false,
    val isEnabled: Boolean = true,
)

@Composable
fun TvChoicePanel(title: String, choices: List<TvChoice>, onClose: () -> Unit, message: String? = null, onSelect: (Int) -> Unit) {
    val entry = rememberEntry()
    val start = remember { choices.indexOfFirst { it.isSelected }.coerceAtLeast(0) }
    TvPanel(title, entry, onClose, message) {
        LazyColumn(
            state = rememberLazyListState((start - CHOICES_ABOVE_SELECTED).coerceAtLeast(0)),
            contentPadding = PaddingValues(vertical = TvSpace.ring),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            itemsIndexed(choices) { index, choice ->
                TvListRow(
                    choice.title,
                    { if (choice.isEnabled) onSelect(index) },
                    Modifier.fillMaxWidth().entersAt(entry, index == start),
                    choice.subtitle,
                    isSelected = choice.isSelected,
                    enabled = choice.isEnabled,
                    icon = choice.icon,
                )
            }
        }
    }
}

@Composable
fun TvPanel(title: String, entry: FocusRequester, onClose: () -> Unit, message: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        LaunchedEffect(entry) {
            withFrameNanos {}
            entry.requestFocus()
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            Column(
                Modifier
                    .fillMaxHeight()
                    .width(PanelWidth)
                    .background(lerp(ArclightTheme.colors.bg, ArclightTheme.colors.surface, PANEL_LIFT))
                    .ignoresHeldKey()
                    .padding(start = PanelStart, top = TvSpace.top, end = PanelEnd, bottom = TvSpace.top),
            ) {
                Text(title, style = TvText.panel, maxLines = 2, overflow = TextOverflow.Ellipsis)
                message?.let { Text(it, Modifier.padding(top = 6.dp), style = TvText.detail, color = ArclightTheme.colors.muted) }
                content()
            }
        }
    }
}

@Composable
private fun Modifier.ignoresHeldKey(): Modifier {
    var hasNewPress by remember { mutableStateOf(false) }
    return onPreviewKeyEvent {
        if (it.type == KeyEventType.KeyDown && it.nativeKeyEvent.repeatCount == 0) hasNewPress = true
        !hasNewPress
    }
}
