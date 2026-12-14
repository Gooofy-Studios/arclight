package studio.gooofy.arclight.features.playback.domain.subtitles

import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.core.model.SubtitlePlacement

internal object SrtParser {
    private val timing = Regex("""(\d+):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d+):(\d{2}):(\d{2})[,.](\d{3})""")
    private val position = Regex("""\{\\an(\d)\}""")

    fun parse(text: String): List<SubtitleCue> = text.blocks().mapNotNull(::cue)

    private fun cue(lines: List<String>): SubtitleCue? {
        val timingLine = lines.indexOfFirst { timing.containsMatchIn(it) }
        if (timingLine < 0) return null
        val time = timing.find(lines[timingLine])!!.groupValues
        val body = lines.drop(timingLine + 1).joinToString("\n")
        val spans = MarkupSpans.parse(body)
        if (spans.isEmpty()) return null
        val placement = position.find(body)?.groupValues?.get(1)?.toInt()?.let(SubtitlePlacement::numpad)
        return SubtitleCue(
            startSeconds = clockSeconds(time[1], time[2], time[3], time[4]),
            endSeconds = clockSeconds(time[5], time[6], time[7], time[8]),
            spans = spans,
            placement = placement ?: SubtitlePlacement(),
        )
    }
}
