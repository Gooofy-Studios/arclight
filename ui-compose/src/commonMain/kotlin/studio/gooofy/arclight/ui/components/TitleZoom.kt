package studio.gooofy.arclight.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.delay

private const val ARRIVAL_DELAY_MILLIS = 100L
private val PRESS_LIFETIME = 1.seconds

class ZoomOrigin(val bounds: Rect, val windowSize: IntSize)

class TitleZoom {
    var isEnabled by mutableStateOf(true)
    private var pending: ZoomOrigin? = null
    private var pressedAt = TimeSource.Monotonic.markNow()
    private val claimed = mutableMapOf<String, ZoomOrigin>()

    fun press(origin: ZoomOrigin?) {
        pending = origin.takeIf { isEnabled }
        pressedAt = TimeSource.Monotonic.markNow()
    }

    fun claim(destinationId: String): ZoomOrigin? = claimed[destinationId] ?: freshPress()?.also {
        claimed[destinationId] = it
        pending = null
    }

    private fun freshPress(): ZoomOrigin? = pending?.takeIf { pressedAt.elapsedNow() < PRESS_LIFETIME }

    fun release(destinationId: String) {
        claimed.remove(destinationId)
    }
}

val LocalTitleZoom = staticCompositionLocalOf { TitleZoom() }

@Composable
fun GlitchOnArrival(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var hasArrived by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(ARRIVAL_DELAY_MILLIS)
        hasArrived = true
    }
    GlitchArrival(hasArrived, modifier, content = content)
}
