package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.core.model.MarkerKind
import studio.gooofy.arclight.core.model.MediaItemType

val PlayerPrompt.Skip.label: String
    get() = when (kind) {
        MarkerKind.Intro -> "Skip intro"
        MarkerKind.Credits -> "Skip credits"
    }

fun PlayerPrompt.Skip.remainingFraction(seconds: Double): Float {
    val length = targetSeconds - startSeconds
    return if (length <= 0) 0f else ((targetSeconds - seconds) / length).coerceIn(0.0, 1.0).toFloat()
}

val PlayerPrompt.UpNext.countdownFraction: Float
    get() = 1f - secondsLeft.toFloat() / PlayerPrompts.UP_NEXT_SECONDS

val PlayerPrompt.UpNext.countdownLabel: String
    get() = if (secondsLeft == 1) "Up next in 1 second" else "Up next in $secondsLeft seconds"

val PlayerPrompt.StillWatching.question: String
    get() = "Still watching ${item.seriesName ?: item.title}?"

val PlayerPrompt.StillWatching.detail: String
    get() = "Playback paused after $STILL_WATCHING_AFTER ${if (item.type == MediaItemType.Episode) "episodes" else "videos"} in a row."
