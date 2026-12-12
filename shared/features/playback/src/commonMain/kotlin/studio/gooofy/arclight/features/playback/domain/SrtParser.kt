package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.SubtitleCue

object SrtParser {
    private val timing = Regex("""(\d+):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d+):(\d{2}):(\d{2})[,.](\d{3})""")
    private val markup = Regex("""<[^>]+>|\{\\[^}]*\}""")

    fun parse(text: String): List<SubtitleCue> =
        text.replace("\r\n", "\n").split(Regex("""\n\s*\n""")).mapNotNull(::cue)

    private fun cue(block: String): SubtitleCue? {
        val lines = block.trim().lines()
        val timingLine = lines.indexOfFirst { timing.containsMatchIn(it) }
        if (timingLine < 0) return null
        val match = timing.find(lines[timingLine])!!.groupValues
        val text = lines.drop(timingLine + 1).joinToString("\n").replace(markup, "").trim()
        if (text.isEmpty()) return null
        return SubtitleCue(seconds(match, 1), seconds(match, 5), text)
    }

    private fun seconds(groups: List<String>, from: Int): Double {
        val (hours, minutes, seconds, millis) = groups.subList(from, from + 4).map { it.toInt() }
        return hours * 3600.0 + minutes * 60 + seconds + millis / 1000.0
    }
}
