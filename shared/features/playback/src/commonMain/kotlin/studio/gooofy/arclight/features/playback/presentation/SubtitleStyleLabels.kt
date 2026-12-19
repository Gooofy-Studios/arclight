package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.core.model.SubtitleSpan
import studio.gooofy.arclight.features.playback.domain.SubtitleBackground
import studio.gooofy.arclight.features.playback.domain.SubtitleColor
import studio.gooofy.arclight.features.playback.domain.SubtitleOpacity
import studio.gooofy.arclight.features.playback.domain.SubtitlePosition
import studio.gooofy.arclight.features.playback.domain.SubtitleSize
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle

val SubtitleSize.label: String
    get() = when (this) {
        SubtitleSize.ExtraLarge -> "Extra large"
        else -> name
    }

val SubtitleColor.label: String
    get() = name

val SubtitleBackground.label: String
    get() = name

val SubtitleOpacity.label: String
    get() = "$percent%"

val SubtitlePosition.label: String
    get() = when {
        percent > 0 -> "+$percent%"
        percent < 0 -> "\u2212${-percent}%"
        else -> "0%"
    }

val SubtitleStyle.summary: String
    get() = "${size.label}, ${color.label}"

val subtitlePreviewCue = SubtitleCue(startSeconds = 0.0, endSeconds = 0.0, spans = listOf(SubtitleSpan("This is how subtitles will look.")))

const val SUBTITLE_IMAGE_NOTE = "Picture-based subtitles (PGS and VobSub, common on Blu-ray and DVD copies) keep their own look."
