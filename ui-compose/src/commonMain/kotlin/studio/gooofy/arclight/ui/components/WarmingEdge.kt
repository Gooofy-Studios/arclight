package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val WARM_UP_MILLIS = 250L
private const val COOL_DOWN_MILLIS = 700
private const val GLOW_LAYERS = 4
private const val TAIL_SHARE = 1.8f
private val EdgeWidth = 1.5.dp
private val GlowStep = 1.5.dp

fun Modifier.warmingEdge(radius: Dp): Modifier = composed {
    val color = ArclightTheme.colors.accentBright
    val reducesMotion = LocalReducesMotion.current
    val light = remember { Animatable(if (reducesMotion) 0f else 1f) }
    LaunchedEffect(Unit) {
        delay(WARM_UP_MILLIS)
        light.animateTo(0f, tween(COOL_DOWN_MILLIS, easing = FastOutSlowInEasing))
    }
    drawWithContent {
        drawContent()
        val strength = light.value
        if (strength <= 0f) return@drawWithContent
        val corner = radius.toPx()
        val tail = corner * TAIL_SHARE
        val edge = topEdge(size.width, corner, tail, inset = EdgeWidth.toPx() / 2)
        repeat(GLOW_LAYERS) { layer ->
            val glow = color.copy(alpha = strength / (layer + 1))
            val fade = Brush.verticalGradient(0f to glow, 1f / TAIL_SHARE to glow, 1f to Color.Transparent, startY = 0f, endY = tail)
            drawPath(edge, fade, style = Stroke(EdgeWidth.toPx() + GlowStep.toPx() * layer * 2))
        }
    }
}

private fun topEdge(width: Float, radius: Float, tail: Float, inset: Float): Path = Path().apply {
    val left = inset
    val right = width - inset
    moveTo(left, inset + tail)
    lineTo(left, inset + radius)
    arcTo(Rect(left, inset, left + radius * 2, inset + radius * 2), 180f, 90f, false)
    lineTo(right - radius, inset)
    arcTo(Rect(right - radius * 2, inset, right, inset + radius * 2), 270f, 90f, false)
    lineTo(right, inset + tail)
}
