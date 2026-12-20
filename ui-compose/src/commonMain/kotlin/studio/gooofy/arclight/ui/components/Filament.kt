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

@Composable
fun Filament(fraction: Float, modifier: Modifier = Modifier, thickness: Dp = 3.dp) {
    val colors = ArclightTheme.colors
    Canvas(modifier.fillMaxWidth().height(thickness)) { drawFilament(colors, fraction.coerceIn(0f, 1f)) }
}

private fun DrawScope.drawFilament(colors: ArclightColors, fraction: Float) {
    val y = size.height / 2
    val start = Offset(0f, y)
    val end = Offset(size.width * fraction, y)
    drawLine(colors.filamentTrack, start, Offset(size.width, y), size.height, StrokeCap.Round)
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
