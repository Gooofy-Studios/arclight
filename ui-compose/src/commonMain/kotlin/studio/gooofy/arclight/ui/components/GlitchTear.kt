package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.gooofy.arclight.ui.theme.ArclightTheme
import kotlin.random.Random

private const val BAND_COUNT = 7
private const val MIN_BAND_SHARE = 0.015f
private const val BAND_SPREAD = 0.055f
private const val MAX_SHIFT_SHARE = 0.09f
private const val EDGE_ALPHA = 0.85f
private const val IDLE_MIN_MILLIS = 3_000L
private const val IDLE_MAX_MILLIS = 6_000L
private val EdgeWidth = 2.dp
private val FringeOffset = 4.dp
private const val CHUNK_COUNT = 4
private const val CHUNK_MIN_SHARE = 0.08f
private const val CHUNK_SPREAD = 0.14f
private const val CHUNK_SHIFT_SHARE = 0.12f
private val MinChunkShift = 12.dp
private val MinChunkHeight = 4.dp
private val ChunkFringeOffset = 3.dp

val LocalShowsGlitches = staticCompositionLocalOf { true }

@Composable
fun WithoutGlitches(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalShowsGlitches provides false, content = content)
}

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
        val fringeOffset = FringeOffset.toPx()
        bands.forEach { band ->
            val top = band.top * size.height
            val height = band.height * size.height
            val shift = band.shift * strength * size.width * MAX_SHIFT_SHARE
            clipRect(0f, top, size.width, top + height) {
                translate(left = shift) { this@drawWithContent.drawContent() }
                drawFringe(shift - fringeOffset, colors.glitchWarm, GlitchStyle.Light.fringe * strength) { this@drawWithContent.drawContent() }
                drawFringe(shift + fringeOffset, colors.glitchCool, GlitchStyle.Light.fringe * strength) { this@drawWithContent.drawContent() }
            }
            val leadingX = if (shift > 0) shift - edge else size.width + shift
            drawRect(colors.glitchWarm.copy(alpha = strength * EDGE_ALPHA), Offset(leadingX, top), Size(edge, height))
            drawRect(colors.glitchCool.copy(alpha = strength * EDGE_ALPHA), Offset(0f, top + height - edge), Size(size.width * strength, edge))
        }
    }
}

private fun Modifier.contentTear(amount: () -> Float, seed: Int): Modifier = composed {
    val colors = ArclightTheme.colors
    val bands = remember(seed) { chunkBands(seed) }
    graphicsLayer().drawWithContent {
        val strength = amount()
        if (strength <= 0f) {
            drawContent()
            return@drawWithContent
        }
        val slices = bands.map { it.slice(size, MinChunkHeight.toPx()) }
        val cutOut = Path().apply {
            addRect(Rect(Offset.Zero, size))
            slices.forEach { addRect(it) }
            fillType = PathFillType.EvenOdd
        }
        clipPath(cutOut) { this@drawWithContent.drawContent() }
        val fringeOffset = ChunkFringeOffset.toPx()
        val fringe = GlitchStyle.Blip.fringe * strength
        bands.zip(slices).forEach { (band, slice) ->
            val shift = band.shift * strength * maxOf(size.width * CHUNK_SHIFT_SHARE, MinChunkShift.toPx())
            clipRect(slice.left, slice.top, slice.right, slice.bottom) {
                drawFringe(shift - fringeOffset, colors.glitchWarm, fringe) { this@drawWithContent.drawContent() }
                drawFringe(shift + fringeOffset, colors.glitchCool, fringe) { this@drawWithContent.drawContent() }
                translate(left = shift) { this@drawWithContent.drawContent() }
            }
        }
    }
}

private fun chunkBands(seed: Int): List<TearBand> {
    val random = Random(seed)
    return List(CHUNK_COUNT) { index ->
        TearBand(
            top = (index + random.nextFloat() * 0.6f) / CHUNK_COUNT,
            height = CHUNK_MIN_SHARE + random.nextFloat() * CHUNK_SPREAD,
            shift = (if (random.nextBoolean()) 1 else -1) * (0.5f + random.nextFloat() * 0.5f),
        )
    }
}

private fun TearBand.slice(size: Size, minHeight: Float): Rect =
    Rect(-size.width, top * size.height, size.width * 2, top * size.height + maxOf(height * size.height, minHeight))

private fun DrawScope.drawFringe(shift: Float, color: Color, opacity: Float, drawContent: DrawScope.() -> Unit) {
    val paint = Paint().apply {
        colorFilter = ColorFilter.tint(color, BlendMode.Modulate)
        blendMode = BlendMode.Screen
        alpha = opacity
    }
    drawContext.canvas.saveLayer(Rect(Offset.Zero, size), paint)
    translate(left = shift) { drawContent() }
    drawContext.canvas.restore()
}

enum class GlitchStyle(val millis: Int, val peak: Float, val fringe: Float = 0.6f) {
    Light(180, 0.5f),
    Blip(250, 1f, fringe = 0.85f),
}

@Composable
fun GlitchArrival(key: Any?, content: @Composable () -> Unit) {
    val pulse = rememberGlitchPulse(key, GlitchStyle.Light)
    Box(Modifier.glitchTear({ pulse.value }, seed = key.hashCode())) { content() }
}

fun Modifier.idleTear(): Modifier = composed {
    var tears by remember { mutableIntStateOf(0) }
    val reducesMotion = LocalReducesMotion.current
    LaunchedEffect(reducesMotion) {
        if (reducesMotion) return@LaunchedEffect
        while (true) {
            delay(Random.nextLong(IDLE_MIN_MILLIS, IDLE_MAX_MILLIS))
            tears++
        }
    }
    val pulse = rememberGlitchPulse(tears, GlitchStyle.Blip, isEnabled = LocalShowsGlitches.current)
    contentTear({ pulse.value }, seed = tears)
}

class GlitchPulse internal constructor(private val animatable: Animatable<Float, *>) {
    val value: Float get() = animatable.value
}

@Composable
fun rememberGlitchPulse(key: Any?, style: GlitchStyle, isEnabled: Boolean = true): GlitchPulse {
    val reducesMotion = LocalReducesMotion.current
    val strength = remember { Animatable(0f) }
    val isFirst = remember { booleanArrayOf(true) }
    LaunchedEffect(key) {
        if (isFirst[0] || reducesMotion || !isEnabled) {
            isFirst[0] = false
            return@LaunchedEffect
        }
        val millis = style.millis
        strength.animateTo(0f, keyframes {
            durationMillis = millis
            style.peak at millis / 6
            0.3f * style.peak at millis / 2
            0.8f * style.peak at millis * 2 / 3
            0f at millis
        })
    }
    return remember(strength) { GlitchPulse(strength) }
}
