package studio.gooofy.arclight.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightControl
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val TAB_GLOW_ALPHA = 0.4f
private const val TAB_EDGE_ALPHA = 0.67f
private const val TAB_FILL_ALPHA = 0.95f
private val ShadowBlur = 18.dp
private val ShadowDrop = 14.dp

data class TabItem<T>(val value: T, val label: String, val icon: ImageVector)

@Composable
fun <T> FloatingTabBar(
    tabs: List<TabItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    showsAllLabels: Boolean = false,
) {
    val colors = ArclightTheme.colors
    val pills = rememberPillTracker()
    Row(
        modifier
            .drawBehind { drawBarShadow(colors.shadow) }
            .background(colors.glass.copy(alpha = TAB_FILL_ALPHA), CircleShape)
            .border(1.dp, colors.line, CircleShape)
            .padding(7.dp)
            .slidingPill(pills, selected, colors.accent, glow = PillGlow(colors.accent.copy(alpha = TAB_GLOW_ALPHA), colors.accentBright.copy(alpha = TAB_EDGE_ALPHA)))
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tabs.forEach { tab ->
            val isSelected = tab.value == selected
            Tab(tab, isSelected, showsLabel = isSelected || showsAllLabels, Modifier.pillSlot(pills, tab.value)) { onSelect(tab.value) }
        }
    }
}

private fun DrawScope.drawBarShadow(color: Color) {
    val shadow = size.toRect().translate(0f, ShadowDrop.toPx())
    drawGlow(color, ShadowBlur.toPx()) { drawRoundRect(shadow, shadow.height / 2, it) }
}

@Composable
private fun <T> Tab(tab: TabItem<T>, isSelected: Boolean, showsLabel: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    val content by animateColorAsState(if (isSelected) colors.onAccent else colors.muted, pillSpring())
    Row(
        modifier
            .height(ArclightControl.tab)
            .defaultMinSize(minWidth = ArclightControl.tab)
            .clip(CircleShape)
            .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = if (showsLabel) 17.dp else 13.dp)
            .animateContentSize(pillSpring()),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(tab.icon, contentDescription = tab.label.takeUnless { showsLabel }, tint = content, modifier = Modifier.size(23.dp))
        if (showsLabel) Text(tab.label, style = ArclightTheme.typography.bodyStrong, color = content)
    }
}
