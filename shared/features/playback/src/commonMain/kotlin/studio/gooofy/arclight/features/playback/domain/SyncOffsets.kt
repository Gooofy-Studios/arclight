package studio.gooofy.arclight.features.playback.domain

import kotlin.math.abs
import kotlin.math.roundToInt

enum class SyncTarget { Subtitles, Audio }

data class SyncOffsets(val subtitleSeconds: Double = 0.0, val audioSeconds: Double = 0.0) {
    operator fun get(target: SyncTarget): Double = when (target) {
        SyncTarget.Subtitles -> subtitleSeconds
        SyncTarget.Audio -> audioSeconds
    }

    fun adjusted(target: SyncTarget, steps: Int): SyncOffsets = with(target, tenths(get(target)) + steps)

    fun reset(target: SyncTarget): SyncOffsets = with(target, 0)

    fun subtitleTime(playbackSeconds: Double): Double = playbackSeconds - subtitleSeconds

    fun forNewFile(): SyncOffsets = copy(subtitleSeconds = 0.0)

    private fun with(target: SyncTarget, tenths: Int): SyncOffsets {
        val seconds = tenths.coerceIn(-LIMIT_TENTHS, LIMIT_TENTHS) / TENTHS_PER_SECOND.toDouble()
        return when (target) {
            SyncTarget.Subtitles -> copy(subtitleSeconds = seconds)
            SyncTarget.Audio -> copy(audioSeconds = seconds)
        }
    }

    companion object {
        fun label(seconds: Double): String {
            val tenths = tenths(seconds)
            val sign = if (tenths > 0) "+" else if (tenths < 0) "-" else ""
            return "$sign${abs(tenths) / TENTHS_PER_SECOND}.${abs(tenths) % TENTHS_PER_SECOND} s"
        }
    }
}

private fun tenths(seconds: Double): Int = (seconds * TENTHS_PER_SECOND).roundToInt()

private const val TENTHS_PER_SECOND = 10
private const val LIMIT_TENTHS = 100
