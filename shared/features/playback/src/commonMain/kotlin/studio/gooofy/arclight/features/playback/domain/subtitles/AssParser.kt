package studio.gooofy.arclight.features.playback.domain.subtitles

import studio.gooofy.arclight.core.model.SubtitleColumn
import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.core.model.SubtitlePlacement
import studio.gooofy.arclight.core.model.SubtitleRow
import studio.gooofy.arclight.core.model.SubtitleSpan

internal object AssParser {
    private const val DEFAULT_PLAY_RES_Y = 288.0
    private const val REFERENCE_FONT_SHARE = 20.0 / DEFAULT_PLAY_RES_Y
    private const val MIN_SCALE = 0.6f
    private const val MAX_SCALE = 1.8f

    private val time = Regex("""(\d+):(\d{2}):(\d{2})\.(\d{1,3})""")
    private val section = Regex("""^\[(.+)]$""")

    fun parse(text: String): List<SubtitleCue> {
        val script = AssScript()
        var current = ""
        text.lineSequence().map(String::trim).forEach { line ->
            section.find(line)?.let {
                current = it.groupValues[1].lowercase()
                return@forEach
            }
            script.read(current, line)
        }
        return script.cues()
    }

    private class AssScript {
        private var playResX = 0.0
        private var playResY = 0.0
        private var styleFormat = emptyList<String>()
        private var eventFormat = emptyList<String>()
        private var isLegacy = false
        private val styles = mutableMapOf<String, AssStyle>()
        private val events = mutableListOf<Map<String, String>>()

        fun read(section: String, line: String) {
            val key = line.substringBefore(':', "").trim().lowercase()
            val value = line.substringAfter(':', "").trim()
            when {
                section == "script info" && key == "playresx" -> playResX = value.toDoubleOrNull() ?: 0.0
                section == "script info" && key == "playresy" -> playResY = value.toDoubleOrNull() ?: 0.0
                section.endsWith("styles") && key == "format" -> {
                    isLegacy = section == "v4 styles"
                    styleFormat = fields(value)
                }
                section.endsWith("styles") && key == "style" -> style(record(styleFormat, value))
                section == "events" && key == "format" -> eventFormat = fields(value)
                section == "events" && key == "dialogue" -> events += record(eventFormat, value)
            }
        }

        fun cues(): List<SubtitleCue> = events.mapNotNull(::cue).sortedBy { it.startSeconds }

        private fun style(values: Map<String, String>) {
            val name = values["name"] ?: return
            val alignment = values["alignment"]?.toIntOrNull()
            styles[name.lowercase()] = AssStyle(
                span = SubtitleSpan(
                    text = "",
                    isItalic = values["italic"].isOn(),
                    isBold = values["bold"].isOn(),
                    isUnderline = values["underline"].isOn(),
                    rgb = values["primarycolour"]?.let(::assColor)?.takeUnless { it == WHITE },
                ),
                placement = alignment?.let { if (isLegacy) legacyPlacement(it) else SubtitlePlacement.numpad(it) } ?: SubtitlePlacement(),
                fontSize = values["fontsize"]?.toDoubleOrNull(),
            )
        }

        private fun cue(event: Map<String, String>): SubtitleCue? {
            val start = event["start"]?.let(::seconds) ?: return null
            val end = event["end"]?.let(::seconds) ?: return null
            val style = styles[event["style"]?.trimStart('*')?.lowercase()] ?: styles["default"] ?: AssStyle()
            val line = AssLine.parse(event["text"].orEmpty(), style)
            if (line.spans.isEmpty()) return null
            return SubtitleCue(start, end, line.spans, line.placement ?: positioned(line.position) ?: style.placement, scale(style.fontSize))
        }

        private fun positioned(position: Pair<Double, Double>?): SubtitlePlacement? {
            val (x, y) = position ?: return null
            val height = playResY.takeIf { it > 0 } ?: DEFAULT_PLAY_RES_Y
            val width = playResX.takeIf { it > 0 } ?: (height * 4 / 3)
            val row = SubtitleRow.entries[(y / height * 3).toInt().coerceIn(0, 2)]
            val column = SubtitleColumn.entries[(x / width * 3).toInt().coerceIn(0, 2)]
            return SubtitlePlacement(row, column)
        }

        private fun scale(fontSize: Double?): Float {
            val size = fontSize ?: return 1f
            val height = playResY.takeIf { it > 0 } ?: DEFAULT_PLAY_RES_Y
            return (size / height / REFERENCE_FONT_SHARE).toFloat().coerceIn(MIN_SCALE, MAX_SCALE)
        }
    }

    private fun fields(value: String): List<String> = value.split(',').map { it.trim().lowercase() }

    private fun record(format: List<String>, value: String): Map<String, String> {
        if (format.isEmpty()) return emptyMap()
        return format.zip(value.split(',', limit = format.size).map(String::trim)).toMap()
    }

    private fun seconds(value: String): Double? =
        time.find(value)?.destructured?.let { (hours, minutes, seconds, fraction) -> clockSeconds(hours, minutes, seconds, fraction) }

    private fun legacyPlacement(alignment: Int): SubtitlePlacement {
        val column = SubtitleColumn.entries[((alignment and 3) - 1).coerceIn(0, 2)]
        val row = when {
            alignment and 8 != 0 -> SubtitleRow.Middle
            alignment and 4 != 0 -> SubtitleRow.Top
            else -> SubtitleRow.Bottom
        }
        return SubtitlePlacement(row, column)
    }

    private fun String?.isOn(): Boolean = this != null && this != "0"
}

internal data class AssStyle(
    val span: SubtitleSpan = SubtitleSpan(""),
    val placement: SubtitlePlacement = SubtitlePlacement(),
    val fontSize: Double? = null,
)

internal const val WHITE = 0xFFFFFF

internal fun assColor(value: String): Int? {
    val hex = value.trim().removePrefix("&H").removePrefix("&h").trimEnd('&').takeLast(6).padStart(6, '0')
    val bgr = hex.toIntOrNull(16) ?: return null
    val blue = bgr shr 16 and 0xFF
    val green = bgr shr 8 and 0xFF
    val red = bgr and 0xFF
    return red shl 16 or (green shl 8) or blue
}
