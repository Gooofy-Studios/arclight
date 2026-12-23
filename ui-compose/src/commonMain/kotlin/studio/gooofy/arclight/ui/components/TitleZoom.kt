package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Easing
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private val PRESS_LIFETIME = 1.seconds

class ZoomOrigin(val bounds: Rect, val windowSize: IntSize, val radius: Dp)

class TitleZoom {
    var isEnabled by mutableStateOf(true)
    var move by mutableStateOf<ZoomMove?>(null)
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
}

class ZoomMove(val destinationId: String, val origin: ZoomOrigin, val easing: Easing)

val LocalTitleZoom = staticCompositionLocalOf { TitleZoom() }
