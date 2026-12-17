package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun <T> SegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fillsWidth: Boolean = true,
    position: (() -> Float)? = null,
) {
    val colors = ArclightTheme.colors
    val pills = rememberPillTracker()
    Row(
        modifier
            .clip(CircleShape)
            .background(colors.surface)
            .border(1.dp, colors.line, CircleShape)
            .padding(5.dp)
            .slidingPill(pills, selected, colors.accent, position?.let { PillTrack(options.map { it.first }, it) })
            .selectableGroup(),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                Modifier
                    .then(if (fillsWidth) Modifier.weight(1f) else Modifier)
                    .pillSlot(pills, value)
                    .clip(CircleShape)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(value) }
                    .padding(horizontal = if (fillsWidth) ArclightSpace.s else ArclightSpace.l, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = ArclightTheme.typography.bodyStrong, color = if (isSelected) colors.onAccent else colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
