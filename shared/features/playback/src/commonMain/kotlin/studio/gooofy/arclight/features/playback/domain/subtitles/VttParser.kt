package studio.gooofy.arclight.features.playback.domain.subtitles

import studio.gooofy.arclight.core.model.SubtitleColumn
import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.core.model.SubtitlePlacement
import studio.gooofy.arclight.core.model.SubtitleRow

internal object VttParser {
    private const val TOP_LINE_LIMIT = 4
    private const val TOP_PERCENT_LIMIT = 33
    private const val BOTTOM_PERCENT_LIMIT = 67

    private val timing = Regex("""(?:(\d+):)?(\d{2}):(\d{2})\.(\d{3})\s*-->\s*(?:(\d+):)?(\d{2}):(\d{2})\.(\d{3})(.*)""")
    private val setting = Regex("""(\w+):(\S+)""")

    fun parse(text: String): List<SubtitleCue> = text.blocks().mapNotNull(::cue)

    private fun cue(lines: List<String>): SubtitleCue? {
        val timingLine = lines.indexOfFirst { timing.containsMatchIn(it) }
        if (timingLine < 0) return null
        val time = timing.find(lines[timingLine])!!.groupValues
        val spans = MarkupSpans.parse(lines.drop(timingLine + 1).joinToString("\n"))
        if (spans.isEmpty()) return null
        return SubtitleCue(
            startSeconds = clockSeconds(time[1], time[2], time[3], time[4]),
            endSeconds = clockSeconds(time[5], time[6], time[7], time[8]),
            spans = spans,
            placement = placement(time[9]),
        )
    }

    private fun placement(settings: String): SubtitlePlacement {
        val values = setting.findAll(settings).associate { it.groupValues[1] to it.groupValues[2] }
        return SubtitlePlacement(row(values["line"]), column(values["align"]))
    }

    private fun row(line: String?): SubtitleRow {
        val value = line?.substringBefore(',') ?: return SubtitleRow.Bottom
        if (value.endsWith("%")) {
            val percent = value.removeSuffix("%").toDoubleOrNull() ?: return SubtitleRow.Bottom
            return when {
                percent < TOP_PERCENT_LIMIT -> SubtitleRow.Top
                percent < BOTTOM_PERCENT_LIMIT -> SubtitleRow.Middle
                else -> SubtitleRow.Bottom
            }
        }
        val number = value.toIntOrNull() ?: return SubtitleRow.Bottom
        return if (number in 0 until TOP_LINE_LIMIT) SubtitleRow.Top else SubtitleRow.Bottom
    }

    private fun column(align: String?): SubtitleColumn = when (align) {
        "start", "left" -> SubtitleColumn.Left
        "end", "right" -> SubtitleColumn.Right
        else -> SubtitleColumn.Center
    }
}
