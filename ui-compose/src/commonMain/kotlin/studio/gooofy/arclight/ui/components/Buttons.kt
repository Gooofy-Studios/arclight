package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightColors
import studio.gooofy.arclight.ui.theme.ArclightControl
import studio.gooofy.arclight.ui.theme.ArclightIcons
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
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .alpha(if (enabled || isLoading) 1f else DISABLED_ALPHA)
            .height(if (isCompact) CompactButtonHeight else ArclightControl.button)
            .then(if (style == ButtonStyle.Primary) Modifier.pressGlitch(interaction) else Modifier)
            .then(if (style == ButtonStyle.Primary) Modifier.shadow(12.dp, CircleShape, spotColor = colors.shadow) else Modifier)
            .clip(CircleShape)
            .background(style.containerColor(colors))
            .clickable(interaction, LocalIndication.current, enabled = enabled && !isLoading, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (isCompact) ArclightSpace.s else ArclightSpace.xl),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLoading) {
            BusyDial(text, content)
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
fun BackButtons(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        CircleButton(ArclightIcons.ArrowBack, "Back", onBack)
        LocalGoHome.current?.let { CircleButton(ArclightIcons.Home, "Home", it) }
    }
}

val backButtonsWidth: Dp
    @Composable get() = if (LocalGoHome.current == null) ArclightControl.iconButton else ArclightControl.iconButton * 2 + ArclightSpace.xs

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
    CircleButton(onClick, modifier, size, container) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(size * 0.45f))
    }
}

@Composable
fun CircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = ArclightControl.iconButton,
    container: Color = ArclightTheme.colors.glass,
    content: @Composable () -> Unit,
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
        content()
    }
}
