package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.MarkerKind
import studio.gooofy.arclight.core.model.MediaItem

sealed interface PlaybackWindow {
    data class Intro(val startSeconds: Double, val endSeconds: Double) : PlaybackWindow

    data class Ending(val creditsEndSeconds: Double?, val creditsStartSeconds: Double? = null) : PlaybackWindow {
        val hasCredits: Boolean get() = creditsEndSeconds != null
    }

    companion object {
        private const val UP_NEXT_LEAD_SECONDS = 20.0

        fun of(item: MediaItem, seconds: Double): PlaybackWindow? =
            intro(item, seconds) ?: credits(item, seconds) ?: closingSeconds(item, seconds)

        private fun intro(item: MediaItem, seconds: Double): Intro? = item.details.markers
            .filter { it.kind == MarkerKind.Intro }
            .firstNotNullOfOrNull { marker -> marker.endSeconds?.takeIf { seconds >= marker.startSeconds && seconds < it }?.let { Intro(marker.startSeconds, it) } }

        private fun credits(item: MediaItem, seconds: Double): Ending? {
            val start = item.details.creditsStartSeconds ?: return null
            val end = item.runtimeSeconds ?: return null
            return Ending(end, start).takeIf { seconds >= start }
        }

        private fun closingSeconds(item: MediaItem, seconds: Double): Ending? {
            val runtime = item.runtimeSeconds?.takeIf { it > UP_NEXT_LEAD_SECONDS } ?: return null
            return Ending(creditsEndSeconds = null).takeIf { item.details.creditsStartSeconds == null && seconds >= runtime - UP_NEXT_LEAD_SECONDS }
        }
    }
}
