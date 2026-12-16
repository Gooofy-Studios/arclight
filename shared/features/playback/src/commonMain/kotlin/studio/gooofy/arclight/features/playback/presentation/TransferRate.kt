package studio.gooofy.arclight.features.playback.presentation

import kotlin.math.roundToInt

object TransferRate {
    private const val KILOBYTE = 1_000.0
    private const val MEGABYTE = 1_000_000.0
    private const val TENTH_OF_MEGABYTE = 100_000.0

    fun label(bytesPerSecond: Double): String = when {
        bytesPerSecond < KILOBYTE -> "${bytesPerSecond.roundToInt()} B/s"
        bytesPerSecond < MEGABYTE -> "${(bytesPerSecond / KILOBYTE).roundToInt()} KB/s"
        else -> (bytesPerSecond / TENTH_OF_MEGABYTE).roundToInt().let { "${it / 10}.${it % 10} MB/s" }
    }
}
