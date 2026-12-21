package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

private const val STAGGER_MILLIS = 70L
private const val ARRIVAL_MILLIS = 400L
private const val ROWS_ANIMATED = 8
private const val FLICKER_START = 0.4f
private const val FLICKER_END = 0.46f
private const val FLICKER_ALPHA = 0.3f
private val Drop = 24.dp

@Stable
class RowReveal internal constructor() {
    internal var elapsed by mutableLongStateOf(Long.MAX_VALUE)

    internal fun progress(index: Int): Float =
        if (elapsed == Long.MAX_VALUE) 1f else ((elapsed - index * STAGGER_MILLIS).toFloat() / ARRIVAL_MILLIS).coerceIn(0f, 1f)
}

@Composable
fun rememberRowReveal(isReady: Boolean): RowReveal {
    val reveal = remember { RowReveal() }
    var hasRevealed by rememberSaveable { mutableStateOf(false) }
    val reducesMotion = LocalReducesMotion.current
    LaunchedEffect(isReady) {
        if (!isReady || hasRevealed || reducesMotion) return@LaunchedEffect
        hasRevealed = true
        val total = ROWS_ANIMATED * STAGGER_MILLIS + ARRIVAL_MILLIS
        val start = withFrameMillis { it }
        reveal.elapsed = 0
        while (reveal.elapsed < total) reveal.elapsed = withFrameMillis { it } - start
        reveal.elapsed = Long.MAX_VALUE
    }
    return reveal
}

fun Modifier.rowArrival(reveal: RowReveal, index: Int): Modifier = graphicsLayer {
    val progress = reveal.progress(index)
    translationY = (1 - FastOutSlowInEasing.transform(progress)) * Drop.toPx()
    alpha = if (progress in FLICKER_START..FLICKER_END) FLICKER_ALPHA else (progress * 2).coerceAtMost(1f)
}
