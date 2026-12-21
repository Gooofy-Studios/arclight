package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import studio.gooofy.arclight.ui.theme.ArclightTheme
import kotlin.random.Random

private const val BAND_COUNT = 7
private const val MIN_BAND_SHARE = 0.015f
private const val BAND_SPREAD = 0.055f
private const val MAX_SHIFT_SHARE = 0.09f
private const val EDGE_ALPHA = 0.85f
private const val FRINGE_ALPHA = 0.6f
private const val ARRIVAL_MILLIS = 250
private val EdgeWidth = 2.dp
private val FringeOffset = 4.dp

private class TearBand(val top: Float, val height: Float, val shift: Float)

private fun tearBands(seed: Int): List<TearBand> {
    val random = Random(seed)
    return List(BAND_COUNT) {
        TearBand(
            top = random.nextFloat(),
            height = MIN_BAND_SHARE + random.nextFloat() * BAND_SPREAD,
            shift = (if (random.nextBoolean()) 1 else -1) * (0.4f + random.nextFloat() * 0.6f),
        )
    }
}

fun Modifier.glitchTear(amount: () -> Float, seed: Int = 1): Modifier = composed {
    val colors = ArclightTheme.colors
    val bands = remember(seed) { tearBands(seed) }
    graphicsLayer().drawWithContent {
        drawContent()
        val strength = amount()
        if (strength <= 0f) return@drawWithContent
        val edge = EdgeWidth.toPx()
        val fringe = FringeOffset.toPx()
        bands.forEach { band ->
            val top = band.top * size.height
            val height = band.height * size.height
            val shift = band.shift * strength * size.width * MAX_SHIFT_SHARE
            clipRect(0f, top, size.width, top + height) {
                translate(left = shift) { this@drawWithContent.drawContent() }
                drawFringe(shift - fringe, colors.glitchWarm, strength) { this@drawWithContent.drawContent() }
                drawFringe(shift + fringe, colors.glitchCool, strength) { this@drawWithContent.drawContent() }
            }
            val leadingX = if (shift > 0) shift - edge else size.width + shift
            drawRect(colors.glitchWarm.copy(alpha = strength * EDGE_ALPHA), Offset(leadingX, top), Size(edge, height))
            drawRect(colors.glitchCool.copy(alpha = strength * EDGE_ALPHA), Offset(0f, top + height - edge), Size(size.width * strength, edge))
        }
    }
}

private fun DrawScope.drawFringe(shift: Float, color: Color, strength: Float, drawContent: DrawScope.() -> Unit) {
    val paint = Paint().apply {
        colorFilter = ColorFilter.tint(color, BlendMode.Modulate)
        blendMode = BlendMode.Screen
        alpha = FRINGE_ALPHA * strength
    }
    drawContext.canvas.saveLayer(Rect(Offset.Zero, size), paint)
    translate(left = shift) { drawContent() }
    drawContext.canvas.restore()
}

@Composable
fun GlitchArrival(key: Any?, modifier: Modifier = Modifier, isEnabled: Boolean = true, content: @Composable () -> Unit) {
    val pulse = rememberGlitchPulse(key, isEnabled = isEnabled)
    Box(modifier.glitchTear({ pulse.value }, seed = key.hashCode())) { content() }
}

class GlitchPulse internal constructor(private val animatable: Animatable<Float, *>, private val sweepAnimatable: Animatable<Float, *>) {
    val value: Float get() = animatable.value
    val sweep: Float get() = sweepAnimatable.value
    val isRunning: Boolean get() = sweepAnimatable.isRunning
}

@Composable
fun rememberGlitchPulse(key: Any?, millis: Int = ARRIVAL_MILLIS, isEnabled: Boolean = true): GlitchPulse {
    val reducesMotion = LocalReducesMotion.current
    val strength = remember { Animatable(0f) }
    val sweep = remember { Animatable(1f) }
    val isFirst = remember { booleanArrayOf(true) }
    LaunchedEffect(key) {
        if (isFirst[0] || reducesMotion || !isEnabled) {
            isFirst[0] = false
            return@LaunchedEffect
        }
        sweep.snapTo(0f)
        coroutineScope {
            launch { sweep.animateTo(1f, keyframes { durationMillis = millis; 1f at millis using LinearEasing }) }
            strength.animateTo(0f, keyframes {
                durationMillis = millis
                1f at millis / 6
                0.3f at millis / 2
                0.8f at millis * 2 / 3
                0f at millis
            })
        }
    }
    return remember(strength, sweep) { GlitchPulse(strength, sweep) }
}
