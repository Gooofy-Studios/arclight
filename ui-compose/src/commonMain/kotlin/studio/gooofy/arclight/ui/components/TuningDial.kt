package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val TickWidth = 2.dp
private val NeedleHeight = 22.dp
private val MajorTick = 12.dp
private val MinorTick = 7.dp
private const val MAJOR_EVERY = 3
private const val TICK_ALPHA = 0.35f
private val NeedleBlur = 5.dp
private const val SWEEP_MILLIS = 1800

@Composable
fun TuningDial(count: Int, needle: Float, modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    Spacer(modifier.height(NeedleHeight).drawBehind { drawDial(count, needle, colors.text, colors.accentBright) })
}

@Composable
fun SweepingDial(count: Int, modifier: Modifier = Modifier) {
    TuningDial(count, sweepingNeedle(count), modifier)
}

@Composable
private fun sweepingNeedle(count: Int): Float {
    val last = (count - 1).toFloat()
    if (LocalReducesMotion.current) return last / 2
    val needle by rememberInfiniteTransition().animateFloat(0f, last, infiniteRepeatable(tween(SWEEP_MILLIS, easing = FastOutSlowInEasing), RepeatMode.Reverse))
    return needle
}

private fun DrawScope.drawDial(count: Int, needle: Float, tick: Color, glow: Color) {
    val width = TickWidth.toPx()
    val gap = if (count > 1) (size.width - width) / (count - 1) else 0f
    val needleIndex = needle.toInt().takeIf { needle == it.toFloat() }
    for (index in 0 until count) {
        if (index == needleIndex) continue
        val height = (if (index % MAJOR_EVERY == 0) MajorTick else MinorTick).toPx()
        drawRoundRect(tick.copy(alpha = TICK_ALPHA), Offset(index * gap, size.height - height), Size(width, height), CornerRadius(width / 2))
    }
    val last = (count - 1).coerceAtLeast(0).toFloat()
    val wrap = (needle - last).coerceIn(0f, 1f)
    drawNeedle(needle.coerceIn(0f, last) * gap, glow, strength = 1 - wrap)
    if (wrap > 0f) drawNeedle(0f, glow, strength = wrap)
}

private fun DrawScope.drawNeedle(x: Float, glow: Color, strength: Float) {
    val width = TickWidth.toPx()
    val height = NeedleHeight.toPx()
    drawGlow(glow, NeedleBlur.toPx(), alpha = strength) { drawRoundRect(Rect(Offset(x, 0f), Size(width, height)), width / 2, it) }
    drawRoundRect(glow.copy(alpha = strength), Offset(x, 0f), Size(width, height), CornerRadius(width / 2))
}
