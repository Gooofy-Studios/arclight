package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun PanelOptionRow(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null,
    tag: String? = null,
    isEnabled: Boolean = true,
    inset: Dp = 22.dp,
) {
    val colors = ArclightTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (isEnabled) 1f else 0.45f)
            .selectable(selected = isSelected, enabled = isEnabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = inset, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ArclightIcons.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp).alpha(if (isSelected) 1f else 0f))
        Column(Modifier.weight(1f)) {
            Text(title, style = ArclightTheme.typography.bodyStrong, color = if (isSelected) colors.accent else colors.text)
            subtitle?.let { Text(it, style = ArclightTheme.typography.caption, color = colors.muted) }
        }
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
