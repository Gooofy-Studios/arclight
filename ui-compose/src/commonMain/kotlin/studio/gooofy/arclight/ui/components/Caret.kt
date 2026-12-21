package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val BLINK_MILLIS = 1060
private const val BLINK_OFF_AT = 530

@Composable
fun GlowingCaret(width: Dp, height: Dp, modifier: Modifier = Modifier, blinks: Boolean = true) {
    val color = ArclightTheme.colors.accentBright
    val shown = if (blinks && !LocalReducesMotion.current) blink() else 1f
    Box(
        modifier
            .size(width, height)
            .graphicsLayer { alpha = shown }
            .shadow(6.dp, RectangleShape, ambientColor = color, spotColor = color)
            .background(color),
    )
}

@Composable
private fun blink(): Float {
    val shown by rememberInfiniteTransition().animateFloat(
        1f,
        1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = BLINK_MILLIS
                1f at BLINK_OFF_AT - 1
                0f at BLINK_OFF_AT
                0f at BLINK_MILLIS - 1
            },
        ),
    )
    return shown
}
