package studio.gooofy.arclight.features.playback.presentation

import kotlin.math.abs
import kotlin.math.roundToInt

object SwipeSeek {
    const val SECONDS_PER_WIDTH = 180.0
    private const val SIDEWAYS_RATIO = 2.0

    fun target(startSeconds: Double, widthFraction: Double, durationSeconds: Double): Double =
        (startSeconds + widthFraction * SECONDS_PER_WIDTH).coerceIn(0.0, durationSeconds.coerceAtLeast(0.0))

    fun isSideways(dx: Double, dy: Double): Boolean = abs(dx) >= abs(dy) * SIDEWAYS_RATIO

    fun deltaLabel(seconds: Double): String {
        val total = abs(seconds).roundToInt()
        val sign = if (seconds < 0) "−" else "+"
        return "$sign${total / 60}:${(total % 60).toString().padStart(2, '0')}"
    }
}
