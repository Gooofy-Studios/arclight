package studio.gooofy.arclight.android.player

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings
import studio.gooofy.arclight.features.playback.presentation.SwipeZone
import studio.gooofy.arclight.features.playback.presentation.VideoZoom
import kotlin.math.abs

private const val SWIPE_TRAVEL = 0.35f

enum class ScreenSide {
    Leading,
    Trailing;

    val adjustsBrightness: Boolean get() = this == Trailing

    companion object {
        val Volume = Leading
    }
}

class PlayerGestureHandlers(
    val onTap: () -> Unit,
    val onDoubleTap: (ScreenSide) -> Unit,
    val onHold: (Boolean) -> Unit,
    val onSwipeStart: (ScreenSide) -> Unit,
    val onSwipe: (ScreenSide, Float) -> Unit,
    val onSwipeEnd: () -> Unit,
    val onScrubStart: () -> Unit,
    val onScrub: (widthFraction: Float) -> Unit,
    val onScrubEnd: () -> Unit,
    val onPinch: (zoomsIn: Boolean) -> Unit,
    val onZoom: (factor: Double) -> Unit,
    val onZoomEnd: () -> Unit,
)

data class PlayerGestureOptions(val isLocked: Boolean, val controls: PlayerControlSettings)

@Composable
fun Modifier.playerGestures(options: PlayerGestureOptions, handlers: PlayerGestureHandlers): Modifier {
    val current by rememberUpdatedState(handlers)
    return this
        .pointerInput(options) { detectTaps(options) { current } }
        .then(if (options.isLocked) Modifier else Modifier.pointerInput(options) { detectDrags(options.controls) { current } })
        .then(if (options.isLocked) Modifier else Modifier.pointerInput(Unit) { detectPinch { current } })
}

private suspend fun PointerInputScope.detectTaps(options: PlayerGestureOptions, handlers: () -> PlayerGestureHandlers) {
    val active = !options.isLocked
    var isHolding = false
    detectTapGestures(
        onTap = { handlers().onTap() },
        onDoubleTap = if (active && options.controls.doubleTapSkips) { offset -> handlers().onDoubleTap(side(offset)) } else null,
        onLongPress = if (active && options.controls.holdSpeed.rate != null) { offset ->
            if (side(offset) == ScreenSide.Trailing) {
                isHolding = true
                handlers().onHold(true)
            }
        } else null,
        onPress = {
            tryAwaitRelease()
            if (isHolding) {
                isHolding = false
                handlers().onHold(false)
            }
        },
    )
}

private suspend fun PointerInputScope.detectDrags(controls: PlayerControlSettings, handlers: () -> PlayerGestureHandlers) {
    var start = Offset.Zero
    var travelled = Offset.Zero
    var hasDirection = false
    var zone: SwipeZone? = null
    fun end() {
        zone?.let { endDrag(it, handlers()) }
        zone = null
    }
    detectDragGestures(
        onDragStart = { offset ->
            start = offset
            travelled = Offset.Zero
            hasDirection = false
            zone = null
        },
        onDragEnd = ::end,
        onDragCancel = ::end,
        onDrag = { change, amount ->
            if (!hasDirection) {
                hasDirection = true
                zone = SwipeZone.of(start.x / size.width.toDouble(), amount.x.toDouble(), amount.y.toDouble(), controls)
                zone?.let { beginDrag(it, handlers()) }
            }
            val current = zone ?: return@detectDragGestures
            change.consume()
            travelled += amount
            moveDrag(current, travelled, handlers())
        },
    )
}

private fun beginDrag(zone: SwipeZone, handlers: PlayerGestureHandlers) = when (zone) {
    SwipeZone.Seek -> handlers.onScrubStart()
    else -> handlers.onSwipeStart(zone.side)
}

private fun PointerInputScope.moveDrag(zone: SwipeZone, travelled: Offset, handlers: PlayerGestureHandlers) = when (zone) {
    SwipeZone.Seek -> handlers.onScrub(travelled.x / size.width)
    else -> handlers.onSwipe(zone.side, -travelled.y / (size.height * SWIPE_TRAVEL))
}

private fun endDrag(zone: SwipeZone, handlers: PlayerGestureHandlers) = when (zone) {
    SwipeZone.Seek -> handlers.onScrubEnd()
    else -> handlers.onSwipeEnd()
}

private val SwipeZone.side: ScreenSide get() = if (this == SwipeZone.Volume) ScreenSide.Volume else ScreenSide.Trailing

private suspend fun PointerInputScope.detectPinch(handlers: () -> PlayerGestureHandlers) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var pinchStart: Long? = null
        var zoom = 1f
        var isZooming = false
        do {
            val event = awaitPointerEvent()
            if (event.changes.count { it.pressed } < 2) continue
            val now = event.changes.first().uptimeMillis
            val start = pinchStart ?: now.also { pinchStart = it }
            zoom *= event.calculateZoom()
            if (isZooming || now - start > VideoZoom.QUICK_PINCH_MILLIS) {
                isZooming = true
                handlers().onZoom(zoom.toDouble())
                zoom = 1f
            }
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
        when {
            isZooming -> handlers().onZoomEnd()
            abs(zoom - 1f) > VideoZoom.PINCH_THRESHOLD -> handlers().onPinch(zoom > 1f)
        }
    }
}

private fun PointerInputScope.side(offset: Offset): ScreenSide =
    if (offset.x < size.width / 2) ScreenSide.Leading else ScreenSide.Trailing
