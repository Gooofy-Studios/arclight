package studio.gooofy.arclight.core.model

data class SubtitleCue(
    val startSeconds: Double,
    val endSeconds: Double,
    val spans: List<SubtitleSpan>,
    val placement: SubtitlePlacement = SubtitlePlacement(),
    val sizeScale: Float = 1f,
) {
    val text: String get() = spans.joinToString("") { it.text }
}

data class SubtitleSpan(
    val text: String,
    val isItalic: Boolean = false,
    val isBold: Boolean = false,
    val isUnderline: Boolean = false,
    val rgb: Int? = null,
)

enum class SubtitleRow { Top, Middle, Bottom }

enum class SubtitleColumn { Left, Center, Right }

data class SubtitlePlacement(val row: SubtitleRow = SubtitleRow.Bottom, val column: SubtitleColumn = SubtitleColumn.Center) {
    companion object {
        fun numpad(position: Int): SubtitlePlacement? {
            if (position !in 1..9) return null
            val row = when (position) {
                in 7..9 -> SubtitleRow.Top
                in 4..6 -> SubtitleRow.Middle
                else -> SubtitleRow.Bottom
            }
            return SubtitlePlacement(row, SubtitleColumn.entries[(position - 1) % 3])
        }
    }
}

enum class SubtitleFormat(val extension: String) {
    Srt("srt"),
    WebVtt("vtt"),
    Ass("ass"),
    ;

    companion object {
        fun forCodec(codec: String): SubtitleFormat = when (codec.lowercase()) {
            "ass", "ssa" -> Ass
            "webvtt", "vtt" -> WebVtt
            else -> Srt
        }
    }
}
