package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val WARM_UP_MILLIS = 250L
private const val COOL_DOWN_MILLIS = 700
private const val GLOW_LAYERS = 4
private val EdgeWidth = 1.5.dp
private val GlowStep = 1.5.dp

fun Modifier.warmingEdge(inset: Dp): Modifier = composed {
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
        val start = Offset(inset.toPx(), 0f)
        val end = Offset(size.width - inset.toPx(), 0f)
        repeat(GLOW_LAYERS) { layer ->
            val reach = GlowStep.toPx() * layer
            drawLine(color.copy(alpha = strength / (layer + 1)), start.copy(y = reach), end.copy(y = reach), EdgeWidth.toPx() + reach * 2)
        }
    }
}
