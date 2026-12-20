package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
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
private const val NEEDLE_GLOW_ALPHA = 0.3f

@Composable
fun TuningDial(count: Int, needle: Float, modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    Spacer(modifier.height(NeedleHeight).drawBehind { drawDial(count, needle, colors.text, colors.accentBright) })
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
    val x = needle.coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat()) * gap
    val height = NeedleHeight.toPx()
    drawRoundRect(glow.copy(alpha = NEEDLE_GLOW_ALPHA), Offset(x - width * 2, 0f), Size(width * 5, height), CornerRadius(width * 2))
    drawRoundRect(glow, Offset(x, 0f), Size(width, height), CornerRadius(width / 2))
}
