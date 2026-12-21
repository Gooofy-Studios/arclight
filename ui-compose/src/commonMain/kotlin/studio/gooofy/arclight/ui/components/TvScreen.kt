package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val LINE_SHARE = 0.006f
private const val DOT_SHARE = 0.004f
private const val LIT_ALPHA = 0.6f
private const val SQUEEZE_MILLIS = 120
private const val SHRINK_MILLIS = 100
private const val FADE_MILLIS = 60

@Composable
fun TvScreen(onClosed: () -> Unit, content: @Composable (switchOff: () -> Unit) -> Unit) {
    val reducesMotion = LocalReducesMotion.current
    val height = remember { Animatable(1f) }
    val width = remember { Animatable(1f) }
    val fade = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    var isSwitchingOff by remember { mutableStateOf(false) }
    val switchOff: () -> Unit = {
        if (reducesMotion || isSwitchingOff) {
            onClosed()
        } else {
            isSwitchingOff = true
            scope.launch {
                height.animateTo(LINE_SHARE, tween(SQUEEZE_MILLIS, easing = FastOutLinearInEasing))
                width.animateTo(DOT_SHARE, tween(SHRINK_MILLIS, easing = LinearOutSlowInEasing))
                fade.animateTo(0f, tween(FADE_MILLIS))
                onClosed()
            }
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    scaleY = height.value
                    scaleX = width.value
                    alpha = fade.value
                }
                .switchOffLight(isSwitchingOff),
        ) { content(switchOff) }
        if (isSwitchingOff) SwitchOffGlow(isDot = width.value < 1f, Modifier.align(Alignment.Center))
    }
}

private fun Modifier.switchOffLight(isLit: Boolean): Modifier = drawWithContent {
    drawContent()
    if (isLit) drawRect(Color.White.copy(alpha = LIT_ALPHA))
}

@Composable
private fun SwitchOffGlow(isDot: Boolean, modifier: Modifier) {
    val color = ArclightTheme.colors.accentBright
    Canvas(modifier.fillMaxSize()) {
        val glowWidth = if (isDot) 24.dp.toPx() else size.width
        val glowHeight = 40.dp.toPx()
        val topLeft = Offset(center.x - glowWidth / 2, center.y - glowHeight / 2)
        drawOval(
            Brush.radialGradient(listOf(color.copy(alpha = 0.9f), Color.Transparent), center, glowWidth / 2),
            topLeft,
            Size(glowWidth, glowHeight),
        )
    }
}
