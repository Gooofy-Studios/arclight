package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightColors
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightControl
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

enum class ButtonStyle { Primary, Secondary, Ghost }

private const val DISABLED_ALPHA = 0.45f
private val CompactButtonHeight = 46.dp

@Composable
fun ArclightButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    isCompact: Boolean = false,
) {
    val colors = ArclightTheme.colors
    val content = style.contentColor(colors)
    Row(
        modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .height(if (isCompact) CompactButtonHeight else ArclightControl.button)
            .then(if (style == ButtonStyle.Primary) Modifier.shadow(12.dp, CircleShape, spotColor = colors.shadow) else Modifier)
            .clip(CircleShape)
            .background(style.containerColor(colors))
            .clickable(enabled = enabled && !isLoading, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (isCompact) ArclightSpace.s else ArclightSpace.xl),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLoading) {
            CircularProgressIndicator(Modifier.size(20.dp), color = content, strokeWidth = 2.dp)
        } else {
            icon?.let { Icon(it, contentDescription = null, tint = content, modifier = Modifier.size(19.dp)) }
            Text(text, style = ArclightTheme.typography.button, color = content)
        }
    }
}

private fun ButtonStyle.containerColor(colors: ArclightColors): Color = when (this) {
    ButtonStyle.Primary -> colors.accent
    ButtonStyle.Secondary -> colors.raised
    ButtonStyle.Ghost -> Color.Transparent
}

private fun ButtonStyle.contentColor(colors: ArclightColors): Color = when (this) {
    ButtonStyle.Primary -> colors.onAccent
    ButtonStyle.Secondary -> colors.text
    ButtonStyle.Ghost -> colors.accent
}

@Composable
fun CircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = ArclightControl.iconButton,
    container: Color = ArclightTheme.colors.glass,
    tint: Color = ArclightTheme.colors.text,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(container)
            .border(1.dp, ArclightTheme.colors.line, CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(size * 0.45f))
    }
}

@Composable
fun PlayButton(title: String, detail: String?, fillsWidth: Boolean = true, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Row(
        Modifier
            .then(if (fillsWidth) Modifier.fillMaxWidth() else Modifier)
            .height(ArclightControl.button)
            .clip(CircleShape)
            .background(colors.accent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ArclightSpace.xl),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ArclightIcons.Play, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(18.dp))
        Text(title, style = ArclightTheme.typography.button, color = colors.onAccent)
        detail?.let {
            Text(it, style = ArclightTheme.typography.body, color = colors.onAccent, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.alpha(0.72f))
        }
    }
}
