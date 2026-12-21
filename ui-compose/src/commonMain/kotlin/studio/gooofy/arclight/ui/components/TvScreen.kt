package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val LINE_SHARE = 0.006f
private const val DOT_SHARE = 0.004f
private const val LIT_ALPHA = 0.6f
private const val SQUEEZE_MILLIS = 120
private const val SHRINK_MILLIS = 100
private const val FADE_MILLIS = 60
private const val CURTAIN_HOLD_MILLIS = 150L
private const val CURTAIN_LIFT_MILLIS = 250
private const val CURTAIN_SEED = 41
private val CurtainMarkHeight = 44.dp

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
        if (!reducesMotion) TuneInCurtain()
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

@Composable
private fun TuneInCurtain() {
    var size by remember { mutableStateOf(IntSize.Zero) }
    var isShowing by remember { mutableStateOf(true) }
    val lift = remember { Animatable(1f) }
    LaunchedEffect(size) {
        delay(CURTAIN_HOLD_MILLIS)
        lift.animateTo(0f, tween(CURTAIN_LIFT_MILLIS, easing = LinearEasing))
        isShowing = false
    }
    if (!isShowing) return
    Box(
        Modifier.fillMaxSize()
            .onSizeChanged { size = it }
            .graphicsLayer { alpha = lift.value }
            .glitchTear({ if (lift.value > 0.4f) 0f else lift.value * 2 }, seed = CURTAIN_SEED)
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        StaticTexture(Modifier.fillMaxSize(), density = 0.8f, alpha = 0.85f, seed = CURTAIN_SEED)
        ArclightMark(height = CurtainMarkHeight)
    }
}
