package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.core.model.MarkerKind

val PlayerPrompt.Skip.label: String
    get() = when (kind) {
        MarkerKind.Intro -> "Skip intro"
        MarkerKind.Credits -> "Skip credits"
    }

val PlayerPrompt.UpNext.countdownLabel: String
    get() = if (secondsLeft == 1) "Up next in 1 second" else "Up next in $secondsLeft seconds"

val PlayerPrompt.StillWatching.question: String
    get() = "Still watching ${episode.seriesName ?: episode.title}?"

val PlayerPrompt.StillWatching.detail: String
    get() = "Playback paused after $STILL_WATCHING_AFTER episodes in a row."
