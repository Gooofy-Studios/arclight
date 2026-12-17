package studio.gooofy.arclight.android.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.gooofy.arclight.features.playback.presentation.PlaybackSpeed
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

val RoundButtonSize = 40.dp
private val BarButtonSize = 40.dp
private val PlayButtonWidth = 70.dp
private val PlayButtonHeight = 52.dp
private val RoundButtonFill = Color.White.copy(alpha = 0.16f)

@Composable
fun RoundPlayerButton(icon: ImageVector, description: String, onClick: () -> Unit, isActive: Boolean = false, diameter: Dp = RoundButtonSize) {
    val colors = ArclightTheme.colors
    Box(
        Modifier
            .size(diameter)
            .clip(CircleShape)
            .background(if (isActive) colors.accent else RoundButtonFill)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = if (isActive) colors.onAccent else Color.White, modifier = Modifier.size(diameter * 0.52f))
    }
}

@Composable
fun BarPlayerButton(icon: ImageVector, description: String, onClick: () -> Unit, size: Dp = 24.dp, isActive: Boolean = false) {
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
fun PlayPauseButton(isPlaying: Boolean, onClick: () -> Unit, scale: Float = 1f) {
    val colors = ArclightTheme.colors
    Box(
        Modifier
            .size(PlayButtonWidth * scale, PlayButtonHeight * scale)
            .shadow(12.dp, CircleShape)
            .clip(CircleShape)
            .background(colors.accent)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (isPlaying) ArclightIcons.Pause else ArclightIcons.Play,
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = colors.onAccent,
            modifier = Modifier.size(24.dp * scale),
        )
    }
}

private val SkipNumberSize = 9.sp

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
        SkipIcon(seconds, isForward, 30.dp * scale, SkipNumberSize * scale)
    }
}

@Composable
fun SkipIcon(seconds: Int, isForward: Boolean, size: Dp, numberSize: TextUnit = SkipNumberSize) {
    Box(contentAlignment = Alignment.Center) {
        Icon(if (isForward) ArclightIcons.SkipAhead else ArclightIcons.SkipBack, contentDescription = null, tint = Color.White, modifier = Modifier.size(size))
        Text(
            seconds.toString(),
            style = ArclightTheme.typography.caption.copy(fontSize = numberSize, lineHeight = numberSize, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = Color.White,
        )
    }
}
