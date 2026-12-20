package studio.gooofy.arclight.android.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlinx.coroutines.delay
import studio.gooofy.arclight.features.playback.presentation.LoadingMessage
import studio.gooofy.arclight.ui.components.LocalReducesMotion
import studio.gooofy.arclight.ui.components.TuningDial
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme
import kotlin.time.Duration.Companion.seconds

private val TICK = 1.seconds
private val MessageShadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset.Zero, blurRadius = 8f)
private val Dim = Color.Black.copy(alpha = 0.45f)
private val DialMaxWidth = 380.dp
private const val DIAL_WIDTH_SHARE = 0.7f
private const val DIAL_TICKS = 28
private const val SWEEP_MILLIS = 1800

@Composable
fun PlayerLoadingView(isConverted: Boolean, hasStarted: Boolean, modifier: Modifier = Modifier) {
    var elapsed by remember { mutableDoubleStateOf(0.0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(TICK)
            elapsed += 1
        }
    }
    BoxWithConstraints(modifier.fillMaxSize().background(Dim), contentAlignment = Alignment.Center) {
        val dialWidth = minOf(DialMaxWidth, maxWidth * DIAL_WIDTH_SHARE)
        Column(
            Modifier.padding(horizontal = ArclightSpace.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.m),
        ) {
            TuningDial(DIAL_TICKS, sweepingNeedle(), Modifier.width(dialWidth))
            Text(
                "Tuning in…".uppercase(),
                style = ArclightTheme.typography.bodyStrong.copy(letterSpacing = 0.2.em, shadow = MessageShadow),
                color = ArclightTheme.colors.accentBright,
            )
            AnimatedContent(LoadingMessage.text(elapsed, isConverted, hasStarted), transitionSpec = { fadeIn() togetherWith fadeOut() }) { message ->
                message?.let {
                    Text(it, style = ArclightTheme.typography.secondary.copy(shadow = MessageShadow), color = Color.White, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun sweepingNeedle(): Float {
    val last = (DIAL_TICKS - 1).toFloat()
    if (LocalReducesMotion.current) return last / 2
    val sweep = rememberInfiniteTransition()
    val needle by sweep.animateFloat(0f, last, infiniteRepeatable(tween(SWEEP_MILLIS, easing = FastOutSlowInEasing), RepeatMode.Reverse))
    return needle
}
