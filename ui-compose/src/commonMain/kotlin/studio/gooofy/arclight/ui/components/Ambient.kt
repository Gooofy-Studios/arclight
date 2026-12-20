package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val StaticHeight = 520.dp
private const val STATIC_DENSITY = 0.42f
private const val STATIC_ALPHA = 0.385f
private val StaticFalloffShape = StaticFalloff(centerX = 0.3f, centerY = 0.05f, radiusX = 0.75f, radiusY = 0.7f)
private const val RINGS_ALPHA = 0.55f

private class RingPlacement(val size: Dp, val visibleWidth: Dp, val top: Dp)

private val TabletRings = RingPlacement(560.dp, 300.dp, (-260).dp)
private val PhoneRings = RingPlacement(300.dp, 170.dp, (-120).dp)

@Composable
fun AmbientTop(modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    val rings = if (LocalWindowLayout.current.isTablet) TabletRings else PhoneRings
    BoxWithConstraints(modifier.fillMaxSize()) {
        StaticTexture(
            Modifier.fillMaxWidth().height(maxHeight.coerceAtMost(StaticHeight)),
            density = STATIC_DENSITY,
            alpha = STATIC_ALPHA,
            falloff = StaticFalloffShape,
            fade = StaticFade.Down,
        )
        Canvas(Modifier.fillMaxSize().alpha(RINGS_ALPHA)) {
            val ringSize = rings.size.toPx()
            drawRings(Offset(size.width - rings.visibleWidth.toPx(), rings.top.toPx()), ringSize, colors.accentBright)
        }
    }
}

private const val TICK_COUNT = 96
private const val MAJOR_TICK_EVERY = 4
private val MajorTick = 14.dp
private val MinorTick = 6.dp
private val RingEdge = 4.dp
private val HairLine = 0.8.dp

private fun DrawScope.drawRings(topLeft: Offset, diameter: Float, color: Color) {
    val half = diameter / 2
    val center = topLeft + Offset(half, half)
    val hair = Stroke(HairLine.toPx())
    val outer = half - RingEdge.toPx()
    drawCircle(color.copy(alpha = 0.16f), outer, center, style = hair)
    for (index in 0 until TICK_COUNT) {
        val angle = index * 2 * PI / TICK_COUNT
        val length = (if (index % MAJOR_TICK_EVERY == 0) MajorTick else MinorTick).toPx()
        val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
        drawLine(color.copy(alpha = 0.14f), center + direction * outer, center + direction * (outer - length), HairLine.toPx())
    }
    drawCircle(color.copy(alpha = 0.09f), half * 0.84f, center, style = hair)
    val dashes = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 6.dp.toPx()))
    drawCircle(color.copy(alpha = 0.08f), half * 0.68f, center, style = Stroke(HairLine.toPx(), pathEffect = dashes))
    drawCircle(color.copy(alpha = 0.06f), half * 0.5f, center, style = hair)
}
