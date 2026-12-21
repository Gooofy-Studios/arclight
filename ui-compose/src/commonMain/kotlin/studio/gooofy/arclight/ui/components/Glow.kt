package studio.gooofy.arclight.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val GLOW_REACH = 1.1f

fun Modifier.bulbGlow(color: Color, strength: Float = 1f): Modifier = drawBehind {
    if (strength <= 0f) return@drawBehind
    val radius = size.minDimension / 2 * (1 + GLOW_REACH)
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = color.alpha * strength), Color.Transparent), center, radius), radius)
}

fun Modifier.glitchFlash(flash: Float): Modifier = composed {
    val colors = ArclightTheme.colors
    graphicsLayer {
        scaleX = 1 + flash * FLASH_SCALE
        scaleY = 1 + flash * FLASH_SCALE
    }.drawBehind {
        if (flash <= 0f) return@drawBehind
        val shift = FLASH_SHIFT.toPx()
        val radius = size.minDimension / 2
        drawCircle(colors.glitchWarm.copy(alpha = flash), radius, center.copy(x = center.x - shift))
        drawCircle(colors.glitchCool.copy(alpha = flash), radius, center.copy(x = center.x + shift))
        val glow = radius * (1 + GLOW_REACH)
        drawCircle(Brush.radialGradient(listOf(colors.accent.copy(alpha = flash), Color.Transparent), center, glow), glow)
    }
}

private const val FLASH_SCALE = 0.15f
private val FLASH_SHIFT = 2.dp
