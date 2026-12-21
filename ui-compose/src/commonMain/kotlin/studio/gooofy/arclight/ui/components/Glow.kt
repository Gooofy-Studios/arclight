package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val GLOW_REACH = 1.1f
private const val BULB_REACH = 0.7f
private const val BULB_ALPHA = 0.5f

fun Modifier.bulbGlow(color: Color, strength: Float = 1f): Modifier = drawBehind {
    if (strength <= 0f) return@drawBehind
    val radius = size.minDimension / 2 * (1 + BULB_REACH)
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = color.alpha * strength * BULB_ALPHA), Color.Transparent), center, radius), radius)
}

fun Modifier.pressGlitch(interactionSource: InteractionSource): Modifier = composed {
    val colors = ArclightTheme.colors
    val isPressed by interactionSource.collectIsPressedAsState()
    var isShowing by remember { mutableStateOf(false) }
    LaunchedEffect(isPressed) {
        if (isPressed) return@LaunchedEffect run { isShowing = true }
        delay(PRESS_LINGER_MILLIS)
        isShowing = false
    }
    val isOn = isShowing && !LocalReducesMotion.current
    graphicsLayer { translationX = if (isOn) PRESS_JUMP.toPx() else 0f }.drawBehind {
        if (!isOn) return@drawBehind
        val corner = CornerRadius(size.height / 2)
        val split = PRESS_SPLIT.toPx()
        drawRoundRect(colors.glitchWarm, Offset(-split, 0f), size, corner)
        drawRoundRect(colors.glitchCool, Offset(split, 0f), size, corner)
    }
}

fun Modifier.flickerArrival(key: Any?): Modifier = composed {
    val reducesMotion = LocalReducesMotion.current
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(key) {
        if (reducesMotion) return@LaunchedEffect
        alpha.animateTo(1f, keyframes {
            durationMillis = FLICKER_MILLIS
            0.35f at FLICKER_MILLIS / 4
            1f at FLICKER_MILLIS / 2
            0.6f at FLICKER_MILLIS * 3 / 4
        })
    }
    graphicsLayer { this.alpha = alpha.value }
}

private const val FLICKER_MILLIS = 160
private val PRESS_JUMP = 2.dp
private val PRESS_SPLIT = 3.dp
private const val PRESS_LINGER_MILLIS = 150L
