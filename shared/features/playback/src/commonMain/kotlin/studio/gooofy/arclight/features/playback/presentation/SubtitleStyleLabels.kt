package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.core.model.SubtitleSpan
import studio.gooofy.arclight.features.playback.domain.SubtitleBackground
import studio.gooofy.arclight.features.playback.domain.SubtitleColor
import studio.gooofy.arclight.features.playback.domain.SubtitlePosition
import studio.gooofy.arclight.features.playback.domain.SubtitleSize

val SubtitleSize.label: String
    get() = when (this) {
        SubtitleSize.ExtraLarge -> "Extra large"
        else -> name
    }

val SubtitleColor.label: String
    get() = name

val SubtitleBackground.label: String
    get() = name

val SubtitlePosition.label: String
    get() = name

val subtitlePreviewCue = SubtitleCue(startSeconds = 0.0, endSeconds = 0.0, spans = listOf(SubtitleSpan("Subtitles will look like this")))
