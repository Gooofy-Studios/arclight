package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.filamentFraction
import studio.gooofy.arclight.ui.theme.ArclightColors
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val FADED_START_ALPHA = 0.33f
private const val FULL_COLOR_STOP = 0.6f
private const val GLOW_SPREAD = 3f
private const val GLOW_ALPHA = 0.35f
private const val BUFFERED_ALPHA = 2f
private const val TIP_GLOW_SCALE = 1.6f
private const val TIP_CORE_SCALE = 0.45f
private const val CHARGE_MILLIS = 350
private const val SETTLE_MILLIS = 600
private const val CURRENT_GLOW = 1.8f
private const val FLASH_GLOW = 2.5f

@Composable
fun Filament(fraction: Float, modifier: Modifier = Modifier, thickness: Dp = 3.dp, buffered: Float = 0f, tipSize: Dp? = null, glow: Float = 1f) {
    val colors = ArclightTheme.colors
    Canvas(modifier.fillMaxWidth().height(thickness)) {
        val played = fraction.coerceIn(0f, 1f)
        drawFilament(colors, played, buffered.coerceIn(0f, 1f), glow)
        tipSize?.let { drawTip(colors, played, it.toPx() / 2) }
    }
}

@Composable
fun EpisodeFilament(item: MediaItem, modifier: Modifier = Modifier, isCurrent: Boolean = false) {
    val fraction = item.filamentFraction ?: return
    ChargingFilament(fraction, item.userData.played, modifier, glows = isCurrent)
}

@Composable
fun ChargingFilament(fraction: Float, isFinished: Boolean, modifier: Modifier = Modifier, glows: Boolean = false) {
    val reducesMotion = LocalReducesMotion.current
    val shown by animateFloatAsState(fraction, if (reducesMotion) snap() else tween(CHARGE_MILLIS, easing = LinearOutSlowInEasing))
    val flash = remember { Animatable(0f) }
    val wasFinished = remember { booleanArrayOf(isFinished) }
    LaunchedEffect(isFinished) {
        val justFinished = isFinished && !wasFinished[0]
        wasFinished[0] = isFinished
        if (!justFinished || reducesMotion) return@LaunchedEffect
        delay(CHARGE_MILLIS.toLong())
        flash.snapTo(1f)
        flash.animateTo(0f, tween(SETTLE_MILLIS))
    }
    Filament(shown, modifier, glow = (if (glows) CURRENT_GLOW else 1f) + flash.value * FLASH_GLOW)
}

private fun DrawScope.drawFilament(colors: ArclightColors, fraction: Float, buffered: Float, glow: Float) {
    val y = size.height / 2
    val start = Offset(0f, y)
    val end = Offset(size.width * fraction, y)
    drawLine(colors.filamentTrack, start, Offset(size.width, y), size.height, StrokeCap.Round)
    if (buffered > fraction) {
        val track = colors.filamentTrack
        drawLine(track.copy(alpha = (track.alpha * BUFFERED_ALPHA).coerceAtMost(1f)), start, Offset(size.width * buffered, y), size.height, StrokeCap.Round)
    }
    if (fraction <= 0f) return
    drawLine(colors.filamentGlow.copy(alpha = (colors.filamentGlow.alpha * GLOW_ALPHA * glow).coerceAtMost(1f)), start, end, size.height * GLOW_SPREAD * glow, StrokeCap.Round)
    if (glow > 1f) drawLine(colors.accentBright.copy(alpha = (glow - 1f).coerceAtMost(1f) * GLOW_ALPHA), start, end, size.height * GLOW_SPREAD * glow * 2, StrokeCap.Round)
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
