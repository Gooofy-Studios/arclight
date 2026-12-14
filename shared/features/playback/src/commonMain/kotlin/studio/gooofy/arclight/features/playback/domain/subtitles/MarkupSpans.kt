package studio.gooofy.arclight.features.playback.domain.subtitles

import studio.gooofy.arclight.core.model.SubtitleSpan

internal object MarkupSpans {
    private val tag = Regex("""<(/?)([a-zA-Z]+)([^>]*)>|<[^>]*>|\{\\[^}]*\}""")
    private val fontColor = Regex("""color\s*=\s*["']?#?([0-9a-fA-F]{6})""")
    private val namedColors = mapOf(
        "white" to 0xFFFFFF, "lime" to 0x00FF00, "cyan" to 0x00FFFF, "red" to 0xFF0000,
        "yellow" to 0xFFFF00, "magenta" to 0xFF00FF, "blue" to 0x0000FF, "black" to 0x000000,
    )

    fun parse(text: String): List<SubtitleSpan> {
        val spans = mutableListOf<SubtitleSpan>()
        var style = SubtitleSpan("")
        val colors = ArrayDeque<Int?>()
        var start = 0
        tag.findAll(text).forEach { match ->
            spans.append(text.substring(start, match.range.first), style)
            style = style.apply(match, colors)
            start = match.range.last + 1
        }
        spans.append(text.substring(start), style)
        return spans.trimmed()
    }

    private fun SubtitleSpan.apply(match: MatchResult, colors: ArrayDeque<Int?>): SubtitleSpan {
        val (closing, name, attributes) = match.destructured
        val isOpening = closing.isEmpty()
        return when (name.lowercase()) {
            "i" -> copy(isItalic = isOpening)
            "b" -> copy(isBold = isOpening)
            "u" -> copy(isUnderline = isOpening)
            "font", "c" -> if (isOpening) {
                colors.addLast(rgb)
                copy(rgb = color(name, attributes) ?: rgb)
            } else {
                copy(rgb = colors.removeLastOrNull())
            }
            else -> this
        }
    }

    private fun color(name: String, attributes: String): Int? =
        if (name.equals("font", ignoreCase = true)) {
            fontColor.find(attributes)?.groupValues?.get(1)?.toInt(16)
        } else {
            attributes.split('.').firstNotNullOfOrNull { namedColors[it.lowercase()] }
        }
}

internal fun MutableList<SubtitleSpan>.append(text: String, style: SubtitleSpan) {
    if (text.isEmpty()) return
    val last = lastOrNull()
    if (last != null && last.copy(text = "") == style.copy(text = "")) {
        this[lastIndex] = last.copy(text = last.text + text)
    } else {
        add(style.copy(text = text))
    }
}

internal fun List<SubtitleSpan>.trimmed(): List<SubtitleSpan> {
    if (isEmpty()) return this
    val result = toMutableList()
    result[0] = result[0].copy(text = result[0].text.trimStart())
    result[result.lastIndex] = result.last().copy(text = result.last().text.trimEnd())
    return result.filter { it.text.isNotEmpty() }
}
