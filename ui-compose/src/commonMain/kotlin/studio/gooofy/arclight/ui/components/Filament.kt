package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightColors
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val FADED_START_ALPHA = 0.33f
private const val FULL_COLOR_STOP = 0.6f
private const val GLOW_SPREAD = 3f
private const val GLOW_ALPHA = 0.35f
private const val BUFFERED_ALPHA = 2f
private const val TIP_GLOW_SCALE = 1.6f
private const val TIP_CORE_SCALE = 0.45f

@Composable
fun Filament(fraction: Float, modifier: Modifier = Modifier, thickness: Dp = 3.dp, buffered: Float = 0f, tipSize: Dp? = null) {
    val colors = ArclightTheme.colors
    Canvas(modifier.fillMaxWidth().height(thickness)) {
        val played = fraction.coerceIn(0f, 1f)
        drawFilament(colors, played, buffered.coerceIn(0f, 1f))
        tipSize?.let { drawTip(colors, played, it.toPx() / 2) }
    }
}

private fun DrawScope.drawFilament(colors: ArclightColors, fraction: Float, buffered: Float) {
    val y = size.height / 2
    val start = Offset(0f, y)
    val end = Offset(size.width * fraction, y)
    drawLine(colors.filamentTrack, start, Offset(size.width, y), size.height, StrokeCap.Round)
    if (buffered > fraction) {
        val track = colors.filamentTrack
        drawLine(track.copy(alpha = (track.alpha * BUFFERED_ALPHA).coerceAtMost(1f)), start, Offset(size.width * buffered, y), size.height, StrokeCap.Round)
    }
    if (fraction <= 0f) return
    drawLine(colors.filamentGlow.copy(alpha = colors.filamentGlow.alpha * GLOW_ALPHA), start, end, size.height * GLOW_SPREAD, StrokeCap.Round)
    val brush = Brush.horizontalGradient(
        0f to colors.filamentFill.copy(alpha = FADED_START_ALPHA),
        FULL_COLOR_STOP to colors.filamentFill,
        1f to colors.ringArc,
        endX = end.x,
    )
    drawLine(brush, start, end, size.height, StrokeCap.Round)
}

private fun DrawScope.drawTip(colors: ArclightColors, fraction: Float, radius: Float) {
    val tip = Offset(size.width * fraction, size.height / 2)
    drawCircle(colors.filamentGlow.copy(alpha = colors.filamentGlow.alpha * GLOW_ALPHA), radius * TIP_GLOW_SCALE, tip)
    drawCircle(colors.ringArc, radius, tip)
    drawCircle(colors.ringMark, radius * TIP_CORE_SCALE, tip)
}
