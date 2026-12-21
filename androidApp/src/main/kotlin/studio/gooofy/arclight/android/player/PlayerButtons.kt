package studio.gooofy.arclight.android.player

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import studio.gooofy.arclight.features.playback.presentation.PlaybackSpeed
import studio.gooofy.arclight.ui.components.PillPlayButton
import studio.gooofy.arclight.ui.components.RingLabel
import studio.gooofy.arclight.ui.components.RingMark
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

val RoundButtonSize = 48.dp
private val BarButtonSize = 48.dp
private val BarIconSize = 28.dp
private val PlayButtonWidth = 78.dp
private val PlayButtonHeight = 58.dp
private val RoundButtonFill = Color.White.copy(alpha = 0.16f)

@Composable
fun RoundPlayerButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    isActive: Boolean = false,
    diameter: Dp = RoundButtonSize,
    extraTouch: Dp = 0.dp,
) {
    val colors = ArclightTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .overhang(extraTouch)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(extraTouch)
            .size(diameter)
            .clip(CircleShape)
            .indication(interaction, LocalIndication.current)
            .background(if (isActive) colors.accent else RoundButtonFill),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = if (isActive) colors.onAccent else Color.White, modifier = Modifier.size(diameter * 0.5f))
    }
}

private fun Modifier.overhang(extra: Dp): Modifier = layout { measurable, constraints ->
    val inset = extra.roundToPx()
    val placeable = measurable.measure(constraints.offset(2 * inset, 2 * inset))
    layout(placeable.width - 2 * inset, placeable.height - 2 * inset) { placeable.place(-inset, -inset) }
}

@Composable
fun BarPlayerButton(icon: ImageVector, description: String, onClick: () -> Unit, size: Dp = BarIconSize, isActive: Boolean = false) {
    Box(
        Modifier.size(maxOf(BarButtonSize, size + 16.dp)).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = if (isActive) ArclightTheme.colors.accent else Color.White, modifier = Modifier.size(size))
    }
}

@Composable
fun SpeedButton(speed: Double, onClick: () -> Unit) {
    Box(
        Modifier
            .sizeIn(minWidth = BarButtonSize, minHeight = BarButtonSize)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Playback speed" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            PlaybackSpeed.shortLabel(speed),
            style = ArclightTheme.typography.bodyStrong.copy(fontFeatureSettings = "tnum"),
            color = if (speed == PlaybackSpeed.NORMAL) Color.White else ArclightTheme.colors.accent,
        )
    }
}

@Composable
fun PlayPauseButton(isPlaying: Boolean, progress: Float, onClick: () -> Unit, scale: Float = 1f) {
    PillPlayButton(onClick, PlayButtonWidth * scale, PlayButtonHeight * scale, progress, if (isPlaying) RingMark.Pause else RingMark.Play)
}

private val SkipRingSize = 48.dp
private val SkipNumberSize = 13.sp

@Composable
fun SkipButton(seconds: Int, isForward: Boolean, onClick: () -> Unit, scale: Float = 1f) {
    val description = if (isForward) "Forward $seconds seconds" else "Back $seconds seconds"
    Box(
        Modifier
            .size((BarButtonSize + 4.dp) * scale)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        RingLabel(skipLabel(seconds, isForward), Modifier.size(SkipRingSize * scale), textStyle = ArclightTheme.typography.caption.copy(fontSize = SkipNumberSize * scale))
    }
}

fun skipLabel(seconds: Int, isForward: Boolean): String = "${if (isForward) "+" else "−"}$seconds"
