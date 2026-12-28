package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightColors
import studio.gooofy.arclight.ui.theme.ArclightTheme
import kotlin.math.sqrt

enum class StaticFade { None, Down }

data class StaticFalloff(val centerX: Float, val centerY: Float, val radiusX: Float, val radiusY: Float)

private val RowPitch = 2.6.dp
private val DashHeight = 1.6.dp
private val MinDash = 2.dp
private val DashSpread = 9.dp
private val GapSpread = 5.dp
private val StartJitter = 8.dp
private const val BRIGHT_SHARE = 0.82f
private const val MID_SHARE = 0.5f
private const val MIN_DASH_ALPHA = 0.15f
private const val FALLOFF_STRENGTH = 0.85f
private const val FALLOFF_FLOOR = 0.06f
private const val FADE_START = 0.3f

@Composable
fun StaticTexture(
    modifier: Modifier = Modifier,
    density: Float,
    alpha: Float,
    seed: Int = 7,
    falloff: StaticFalloff? = null,
    fade: StaticFade = StaticFade.None,
) {
    val colors = ArclightTheme.colors
    val spec = StaticSpec(density, alpha, seed, falloff, fade)
    val texture = remember(colors, spec) {
        val ink = StaticInk(colors)
        Modifier.drawWithCache {
            val image = sharedStaticImage(spec, ink)
            onDrawBehind { drawImage(image) }
        }
    }
    Spacer(modifier.then(texture))
}

fun Modifier.staticDissolve(solid: () -> Float, grain: () -> Float, seed: Int = 11): Modifier = composed {
    val ink = StaticInk(ArclightTheme.colors)
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        var grains: Pair<Float, ImageBitmap>? = null
        val maskPaint = Paint().apply { blendMode = BlendMode.DstIn }
        onDrawWithContent {
            drawContent()
            val density = grain()
            val image = grains?.takeIf { it.first == density }?.second
                ?: staticImage(StaticSpec(density, 1f, seed, null, StaticFade.None), ink).also { grains = density to it }
            drawIntoCanvas { canvas ->
                canvas.saveLayer(size.toRect(), maskPaint)
                drawRect(Color.Black.copy(alpha = solid().coerceIn(0f, 1f)))
                drawImage(image)
                canvas.restore()
            }
        }
    }
}

private data class StaticSpec(val density: Float, val alpha: Float, val seed: Int, val falloff: StaticFalloff?, val fade: StaticFade)

private data class StaticInk(val bright: Color, val mid: Color, val dim: Color) {
    constructor(colors: ArclightColors) : this(colors.accentBright, colors.accent, colors.muted)
}

private data class StaticKey(val spec: StaticSpec, val ink: StaticInk, val size: Size, val density: Float)

private var lastStatic: Pair<StaticKey, ImageBitmap>? = null

private fun CacheDrawScope.sharedStaticImage(spec: StaticSpec, ink: StaticInk): ImageBitmap {
    val key = StaticKey(spec, ink, size, density)
    return lastStatic?.takeIf { it.first == key }?.second ?: staticImage(spec, ink).also { lastStatic = key to it }
}

private fun CacheDrawScope.staticImage(spec: StaticSpec, ink: StaticInk): ImageBitmap {
    val image = ImageBitmap(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
    CanvasDrawScope().draw(this, layoutDirection, Canvas(image), size) { drawDashes(spec, ink) }
    return image
}

private fun DrawScope.drawDashes(spec: StaticSpec, ink: StaticInk) {
    val random = SeededRandom(spec.seed)
    val pitch = RowPitch.toPx()
    val dashHeight = DashHeight.toPx()
    val rows = (size.height / pitch).toInt()
    for (row in 0 until rows) {
        val y = row * pitch
        var x = -random.next() * StartJitter.toPx()
        while (x < size.width) {
            val length = MinDash.toPx() + random.next() * DashSpread.toPx()
            val weight = spec.falloff?.weightAt(x / size.width, y / size.height) ?: 1f
            val presence = random.next()
            val inkRoll = random.next()
            val alphaRoll = random.next()
            if (presence < spec.density) {
                val color = ink.pick(inkRoll)
                val alpha = (MIN_DASH_ALPHA + alphaRoll * (1 - MIN_DASH_ALPHA)) * weight * spec.alpha * fadeAt(y, spec.fade)
                drawRect(color.copy(alpha = alpha.coerceIn(0f, 1f)), Offset(x, y), Size(length, dashHeight))
            }
            x += length + random.next() * GapSpread.toPx()
        }
    }
}

private fun StaticInk.pick(roll: Float): Color = when {
    roll > BRIGHT_SHARE -> bright
    roll > MID_SHARE -> mid
    else -> dim
}

private fun StaticFalloff.weightAt(x: Float, y: Float): Float {
    val dx = (x - centerX) / radiusX
    val dy = (y - centerY) / radiusY
    val reach = (1 - sqrt(dx * dx + dy * dy)).coerceAtLeast(0f)
    return reach * reach * FALLOFF_STRENGTH + FALLOFF_FLOOR
}

private fun DrawScope.fadeAt(y: Float, fade: StaticFade): Float = when (fade) {
    StaticFade.None -> 1f
    StaticFade.Down -> fadeAlong(y, size.height, FADE_START)
}

private fun fadeAlong(position: Float, length: Float, startShare: Float): Float {
    val start = length * startShare
    return if (position < start) 1f else (1 - (position - start) / (length - start)).coerceAtLeast(0f)
}

private class SeededRandom(seed: Int) {
    private var state = seed.toLong() and MASK

    fun next(): Float {
        state = (state * MULTIPLIER + INCREMENT) and MASK
        return (state.toDouble() / RANGE).toFloat()
    }

    private companion object {
        const val MULTIPLIER = 1664525L
        const val INCREMENT = 1013904223L
        const val MASK = 0xFFFFFFFFL
        const val RANGE = 4294967296.0
    }
}
