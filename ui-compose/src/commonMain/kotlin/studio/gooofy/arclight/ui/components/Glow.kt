package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val BULB_REACH = 0.7f
private const val BULB_ALPHA = 0.5f

internal expect fun Paint.blur(sigma: Float)

internal fun DrawScope.drawGlow(brush: Brush, blur: Float, stroke: Float? = null, alpha: Float = 1f, draw: Canvas.(Paint) -> Unit) {
    if (blur <= 0f || alpha <= 0f) return
    val paint = Paint()
    brush.applyTo(size, paint, alpha)
    stroke?.let {
        paint.style = PaintingStyle.Stroke
        paint.strokeWidth = it
        paint.strokeCap = StrokeCap.Round
    }
    paint.blur(blur)
    drawIntoCanvas { it.draw(paint) }
}

fun DrawScope.drawGlow(color: Color, blur: Float, stroke: Float? = null, alpha: Float = 1f, draw: Canvas.(Paint) -> Unit) =
    drawGlow(SolidColor(color), blur, stroke, alpha, draw)

fun Canvas.drawRoundRect(rect: Rect, radius: Float, paint: Paint) =
    drawRoundRect(rect.left, rect.top, rect.right, rect.bottom, radius, radius, paint)

fun Modifier.glow(shape: Shape, color: Color, blur: Dp, offsetY: Dp = 0.dp): Modifier =
    dropShadow(shape, Shadow(radius = blur * SHADOW_RADIUS_SCALE, color = color, offset = DpOffset(0.dp, offsetY)))

private const val SHADOW_RADIUS_SCALE = 1.732f

fun Modifier.bulbGlow(color: Color, strength: Float = 1f): Modifier = drawBehind {
    if (strength <= 0f) return@drawBehind
    val radius = size.minDimension / 2 * (1 + BULB_REACH)
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = color.alpha * strength * BULB_ALPHA), Color.Transparent), center, radius), radius)
}

fun Modifier.pressGlitch(interactionSource: InteractionSource): Modifier = composed {
    val colors = ArclightTheme.colors
    val isPressed by interactionSource.collectIsPressedAsState()
    var isShowing by remember { mutableStateOf(false) }
    LaunchedEffect(isPressed) {
        if (isPressed) return@LaunchedEffect run { isShowing = true }
        delay(PRESS_LINGER_MILLIS)
        isShowing = false
    }
    val isOn = isShowing && LocalShowsGlitches.current && !LocalReducesMotion.current
    graphicsLayer { translationX = if (isOn) PRESS_JUMP.toPx() else 0f }.drawBehind {
        if (!isOn) return@drawBehind
        val corner = CornerRadius(size.height / 2)
        val split = PRESS_SPLIT.toPx()
        drawRoundRect(colors.glitchWarm, Offset(-split, 0f), size, corner)
        drawRoundRect(colors.glitchCool, Offset(split, 0f), size, corner)
    }
}

private val PRESS_JUMP = 2.dp
private val PRESS_SPLIT = 3.dp
private const val PRESS_LINGER_MILLIS = 150L
