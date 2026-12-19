package studio.gooofy.arclight.features.playback.presentation

import kotlin.math.roundToInt

data class VideoZoom(val scale: Double = 1.0, val offsetX: Double = 0.0, val offsetY: Double = 0.0) {
    val label: String
        get() {
            val tenths = (scale * TENTHS).roundToInt()
            return "${tenths / TENTHS}.${tenths % TENTHS}x"
        }

    fun pinched(change: PinchChange, width: Double, height: Double): VideoZoom {
        val newScale = (scale * change.factor).coerceIn(MIN_SCALE, MAX_SCALE)
        val applied = newScale / scale
        val x = change.focusX - (change.focusX - offsetX - change.panX) * applied
        val y = change.focusY - (change.focusY - offsetY - change.panY) * applied
        return VideoZoom(newScale, x.coercedTo(width, newScale), y.coercedTo(height, newScale))
    }

    fun settled(): VideoZoom = if (scale < SNAP_SCALE) None else this

    private fun Double.coercedTo(length: Double, scale: Double): Double {
        val limit = length * (scale - 1) / 2
        return coerceIn(-limit, limit)
    }

    companion object {
        val None = VideoZoom()

        private const val MIN_SCALE = 1.0
        private const val MAX_SCALE = 5.0
        private const val SNAP_SCALE = 1.05
        private const val TENTHS = 10
    }
}

data class PinchChange(val factor: Double, val focusX: Double, val focusY: Double, val panX: Double, val panY: Double)
