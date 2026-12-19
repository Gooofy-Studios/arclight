package studio.gooofy.arclight.android.player

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.toOffset
import studio.gooofy.arclight.features.playback.presentation.PinchChange
import studio.gooofy.arclight.features.playback.presentation.SwipeSeek
import kotlin.math.abs

private const val SWIPE_TRAVEL = 0.35f
private const val PINCH_THRESHOLD = 0.1f

enum class ScreenSide {
    Leading,
    Trailing;

    val adjustsBrightness: Boolean get() = this == Trailing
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
    val onZoom: (PinchChange, IntSize) -> Unit,
    val onZoomEnd: () -> Unit,
)

data class PlayerGestureOptions(
    val isLocked: Boolean,
    val doubleTapSkips: Boolean,
    val holdSpeeds: Boolean,
    val swipeAdjusts: Boolean,
    val swipeSeeks: Boolean,
    val freeZoom: Boolean,
)

@Composable
fun Modifier.playerGestures(options: PlayerGestureOptions, handlers: PlayerGestureHandlers): Modifier {
    val current by rememberUpdatedState(handlers)
    return this
        .pointerInput(options) { detectTaps(options) { current } }
        .then(if ((options.swipeAdjusts || options.swipeSeeks) && !options.isLocked) Modifier.pointerInput(options) { detectDrags(options) { current } } else Modifier)
        .then(
            when {
                options.isLocked -> Modifier
                options.freeZoom -> Modifier.pointerInput(Unit) { detectZoom { current } }
                else -> Modifier.pointerInput(Unit) { detectPinch { current } }
            },
        )
}

private suspend fun PointerInputScope.detectTaps(options: PlayerGestureOptions, handlers: () -> PlayerGestureHandlers) {
    val active = !options.isLocked
    var isHolding = false
    detectTapGestures(
        onTap = { handlers().onTap() },
        onDoubleTap = if (active && options.doubleTapSkips) { offset -> handlers().onDoubleTap(side(offset)) } else null,
        onLongPress = if (active && options.holdSpeeds) { offset ->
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

private enum class DragAxis { Vertical, Horizontal, Ignored }

private suspend fun PointerInputScope.detectDrags(options: PlayerGestureOptions, handlers: () -> PlayerGestureHandlers) {
    var axis: DragAxis? = null
    var side = ScreenSide.Trailing
    var travelled = Offset.Zero
    fun end() {
        when (axis) {
            DragAxis.Vertical -> handlers().onSwipeEnd()
            DragAxis.Horizontal -> handlers().onScrubEnd()
            else -> Unit
        }
        axis = null
    }
    detectDragGestures(
        onDragStart = { offset ->
            side = side(offset)
            travelled = Offset.Zero
            axis = null
        },
        onDragEnd = ::end,
        onDragCancel = ::end,
        onDrag = { change, amount ->
            val current = axis ?: dragAxis(amount, options).also { axis = it; beginDrag(it, side, handlers()) }
            if (current == DragAxis.Ignored) return@detectDragGestures
            change.consume()
            travelled += amount
            when (current) {
                DragAxis.Vertical -> handlers().onSwipe(side, -travelled.y / (size.height * SWIPE_TRAVEL))
                DragAxis.Horizontal -> handlers().onScrub(travelled.x / size.width)
                DragAxis.Ignored -> Unit
            }
        },
    )
}

private fun dragAxis(amount: Offset, options: PlayerGestureOptions): DragAxis = when {
    SwipeSeek.isSideways(amount.x.toDouble(), amount.y.toDouble()) -> if (options.swipeSeeks) DragAxis.Horizontal else DragAxis.Ignored
    else -> if (options.swipeAdjusts) DragAxis.Vertical else DragAxis.Ignored
}

private fun beginDrag(axis: DragAxis, side: ScreenSide, handlers: PlayerGestureHandlers) = when (axis) {
    DragAxis.Vertical -> handlers.onSwipeStart(side)
    DragAxis.Horizontal -> handlers.onScrubStart()
    DragAxis.Ignored -> Unit
}

private suspend fun PointerInputScope.detectPinch(handlers: () -> PlayerGestureHandlers) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var zoom = 1f
        var hasFired = false
        do {
            val event = awaitPointerEvent()
            if (event.changes.count { it.pressed } < 2) continue
            zoom *= event.calculateZoom()
            if (!hasFired && abs(zoom - 1f) > PINCH_THRESHOLD) {
                hasFired = true
                handlers().onPinch(zoom > 1f)
            }
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
    }
}

private suspend fun PointerInputScope.detectZoom(handlers: () -> PlayerGestureHandlers) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var hasZoomed = false
        do {
            val event = awaitPointerEvent()
            if (event.changes.count { it.pressed } < 2) continue
            val focus = event.calculateCentroid() - size.center.toOffset()
            val pan = event.calculatePan()
            handlers().onZoom(PinchChange(event.calculateZoom().toDouble(), focus.x.toDouble(), focus.y.toDouble(), pan.x.toDouble(), pan.y.toDouble()), size)
            hasZoomed = true
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
        if (hasZoomed) handlers().onZoomEnd()
    }
}

private fun PointerInputScope.side(offset: Offset): ScreenSide =
    if (offset.x < size.width / 2) ScreenSide.Leading else ScreenSide.Trailing
