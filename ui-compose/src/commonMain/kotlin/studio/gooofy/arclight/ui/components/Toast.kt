package studio.gooofy.arclight.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val GLOW_ALPHA = 0.2f
private const val SURFACE_ALPHA = 0.94f
private const val EDGE_ALPHA = 0.27f

@Composable
fun Toast(
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    onDismiss: () -> Unit = {},
) {
    val colors = ArclightTheme.colors
    Row(
        modifier
            .pointerInput(onDismiss) { detectVerticalDragGestures { _, amount -> if (amount > 0) onDismiss() } }
            .padding(horizontal = ArclightSpace.l)
            .glow(CircleShape, colors.accent.copy(alpha = GLOW_ALPHA), blur = 24.dp)
            .clip(CircleShape)
            .background(colors.surface.copy(alpha = SURFACE_ALPHA))
            .border(1.dp, colors.accentBright.copy(alpha = EDGE_ALPHA), CircleShape)
            .padding(start = ArclightSpace.l, end = ArclightSpace.m, top = ArclightSpace.s, bottom = ArclightSpace.s),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArclightMark(height = 15.dp)
        Text(text, style = ArclightTheme.typography.bodyStrong, color = colors.text, maxLines = 1)
        actionLabel?.let {
            Text(
                it,
                style = ArclightTheme.typography.bodyStrong,
                color = colors.accent,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = ArclightSpace.xxs),
            )
        }
    }
}

@Composable
fun BriefToast(text: String, trigger: Int, modifier: Modifier = Modifier) {
    var isShown by remember { mutableStateOf(false) }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        isShown = true
        delay(BriefDuration)
        isShown = false
    }
    AnimatedVisibility(isShown, modifier, enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it }) {
        Toast(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

private val BriefDuration = 2.seconds
