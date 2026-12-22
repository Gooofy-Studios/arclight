package studio.gooofy.arclight.features.playback.domain.subtitles

import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.core.model.SubtitleFormat

private const val WEBVTT_HEADER = "WEBVTT"

object SubtitleParser {
    fun parse(text: String, format: SubtitleFormat): List<SubtitleCue> {
        val normalized = text.removePrefix("﻿").replace("\r\n", "\n").replace('\r', '\n')
        return when (if (normalized.startsWith(WEBVTT_HEADER)) SubtitleFormat.WebVtt else format) {
            SubtitleFormat.Srt -> SrtParser.parse(normalized)
            SubtitleFormat.WebVtt -> VttParser.parse(normalized)
            SubtitleFormat.Ass -> AssParser.parse(normalized)
        }
    }
}

internal fun String.blocks(): List<List<String>> =
    split(Regex("""\n\s*\n""")).map { it.trim('\n').lines() }.filter { it.any(String::isNotBlank) }

internal fun clockSeconds(hours: String?, minutes: String, seconds: String, fraction: String): Double {
    val fractionSeconds = fraction.toInt() / 10.0.pow(fraction.length)
    return (hours?.toIntOrNull() ?: 0) * 3600.0 + minutes.toInt() * 60 + seconds.toInt() + fractionSeconds
}

private fun Double.pow(exponent: Int): Double = (1..exponent).fold(1.0) { value, _ -> value * this }
