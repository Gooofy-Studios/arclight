package studio.gooofy.arclight.features.playback.presentation

import kotlin.math.roundToInt

data class VideoZoom(val scale: Double = 1.0) {
    val label: String
        get() {
            val tenths = (scale * TENTHS).roundToInt()
            return "${tenths / TENTHS}.${tenths % TENTHS}x"
        }

    fun scaled(factor: Double): VideoZoom = VideoZoom((scale * factor).coerceIn(MIN_SCALE, MAX_SCALE))

    fun settled(): VideoZoom = if (scale < SNAP_SCALE) None else this

    companion object {
        val None = VideoZoom()

        const val QUICK_PINCH_MILLIS = 300L
        const val PINCH_THRESHOLD = 0.1

        private const val MIN_SCALE = 1.0
        private const val MAX_SCALE = 5.0
        private const val SNAP_SCALE = 1.05
        private const val TENTHS = 10
    }
}
