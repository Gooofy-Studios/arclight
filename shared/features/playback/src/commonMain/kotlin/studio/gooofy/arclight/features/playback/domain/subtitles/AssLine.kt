package studio.gooofy.arclight.features.playback.domain.subtitles

import studio.gooofy.arclight.core.model.SubtitlePlacement
import studio.gooofy.arclight.core.model.SubtitleSpan

internal class AssLine private constructor(private val style: AssStyle) {
    private val spans = mutableListOf<SubtitleSpan>()
    private var current = style.span
    private var placement: SubtitlePlacement? = null
    private var position: Pair<Double, Double>? = null
    private var isDrawing = false

    companion object {
        private const val BOLD_WEIGHT = 700
        private val overrideBlock = Regex("""\{([^}]*)\}""")
        private val overrideTag = Regex("""\\(an|pos|move|1c|c|i|b|u|p)(?![a-zA-Z])(\([^)]*\)|&H[0-9a-fA-F]+&?|[^\\]*)|\\(r)""")

        fun parse(text: String, style: AssStyle): Result = AssLine(style).run {
            var start = 0
            overrideBlock.findAll(text).forEach { block ->
                appendText(text.substring(start, block.range.first))
                overrideTag.findAll(block.groupValues[1]).forEach { apply(it.groupValues[1].ifEmpty { it.groupValues[3] }, it.groupValues[2]) }
                start = block.range.last + 1
            }
            appendText(text.substring(start))
            Result(spans.trimmed(), placement, position)
        }
    }

    class Result(val spans: List<SubtitleSpan>, val placement: SubtitlePlacement?, val position: Pair<Double, Double>?)

    private fun appendText(raw: String) {
        if (isDrawing) return
        spans.append(raw.replace("\\N", "\n").replace("\\n", " ").replace("\\h", "\u00A0"), current)
    }

    private fun apply(tag: String, value: String) {
        when (tag) {
            "i" -> current = current.copy(isItalic = value.startsWith("1"))
            "b" -> current = current.copy(isBold = value.isBold())
            "u" -> current = current.copy(isUnderline = value.startsWith("1"))
            "c", "1c" -> current = current.copy(rgb = if (value.isEmpty()) style.span.rgb else assColor(value)?.takeUnless { it == WHITE })
            "r" -> current = style.span
            "an" -> placement = value.toIntOrNull()?.let(SubtitlePlacement::numpad)
            "pos", "move" -> position = coordinates(value)
            "p" -> isDrawing = (value.toIntOrNull() ?: 0) > 0
        }
    }

    private fun String.isBold(): Boolean {
        val weight = toIntOrNull() ?: return false
        return weight == 1 || weight >= BOLD_WEIGHT
    }

    private fun coordinates(value: String): Pair<Double, Double>? {
        val numbers = value.trim('(', ')').split(',').mapNotNull { it.trim().toDoubleOrNull() }
        return if (numbers.size >= 2) numbers[0] to numbers[1] else null
    }
}
