package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightColors
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val HEART_UNITS = 14f
private const val LOBE_SWEEP = 139.1f
private const val OUTLINE_RATIO = 0.09f
private const val FLASH_SCALE = 0.15f
private const val GLOW_REACH = 0.9f
private const val GLOW_ALPHA = 0.6f
private val FlashShift = 2.dp

@Composable
fun FavoriteHeart(isOn: Boolean, flash: Float, modifier: Modifier = Modifier, tint: Color? = null) {
    val colors = ArclightTheme.colors
    Canvas(
        modifier.graphicsLayer {
            scaleX = 1 + flash * FLASH_SCALE
            scaleY = 1 + flash * FLASH_SCALE
        },
    ) {
        val heart = heartPath(size)
        when {
            !isOn -> drawPath(heart, tint ?: colors.text, style = Stroke(size.minDimension * OUTLINE_RATIO, join = StrokeJoin.Round))
            tint != null -> drawPath(heart, tint)
            else -> drawLitHeart(heart, colors, flash)
        }
    }
}

private fun DrawScope.drawLitHeart(heart: Path, colors: ArclightColors, flash: Float) {
    val glow = size.minDimension * GLOW_REACH
    drawCircle(Brush.radialGradient(listOf(colors.accent.copy(alpha = GLOW_ALPHA + (1 - GLOW_ALPHA) * flash), Color.Transparent), center, glow), glow)
    val shift = FlashShift.toPx() * flash
    translate(left = -shift) { drawPath(heart, colors.glitchWarm.copy(alpha = flash)) }
    translate(left = shift) { drawPath(heart, colors.glitchCool.copy(alpha = flash)) }
    drawPath(heart, colors.accent)
}

private fun heartPath(size: Size): Path {
    val unit = size.minDimension / HEART_UNITS
    val origin = Offset(size.width / 2 - HEART_UNITS / 2 * unit, size.height / 2 - HEART_UNITS / 2 * unit)
    fun point(x: Float, y: Float) = Offset(origin.x + x * unit, origin.y + y * unit)
    fun lobe(centerX: Float) = Rect(point(centerX, 4f), 4f * unit)
    val tip = point(7f, 14f)
    return Path().apply {
        moveTo(tip.x, tip.y)
        curveTo(tip, point(0f, 9.6f), point(0f, 4f))
        arcTo(lobe(4f), 180f, LOBE_SWEEP, false)
        arcTo(lobe(10f), 220.9f, LOBE_SWEEP, false)
        curveTo(point(14f, 9.6f), tip, tip)
        close()
    }
}

private fun Path.curveTo(first: Offset, second: Offset, end: Offset) = cubicTo(first.x, first.y, second.x, second.y, end.x, end.y)
