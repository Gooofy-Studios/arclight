package studio.gooofy.arclight.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val TrackWidth = 52.dp
private val TrackHeight = 32.dp
private val KnobSize = 26.dp
private val KnobInset = 3.dp

private const val DARK_ON_TRACK_ALPHA = 0.33f

@Composable
fun ArclightToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    val litTrack = if (ArclightTheme.isDark) colors.accent.copy(alpha = DARK_ON_TRACK_ALPHA) else colors.accent
    val track by animateColorAsState(if (checked) litTrack else colors.raised)
    val knob by animateColorAsState(if (checked) colors.ringMark else colors.muted)
    val glow by animateFloatAsState(if (checked) 1f else 0f)
    val knobOffset by animateDpAsState(if (checked) TrackWidth - KnobSize - KnobInset * 2 else 0.dp)
    Box(
        modifier
            .size(TrackWidth, TrackHeight)
            .clip(CircleShape)
            .background(track)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(KnobInset),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = knobOffset)
                .size(KnobSize)
                .bulbGlow(colors.accentBright, glow)
                .background(knob, CircleShape),
        )
    }
}
