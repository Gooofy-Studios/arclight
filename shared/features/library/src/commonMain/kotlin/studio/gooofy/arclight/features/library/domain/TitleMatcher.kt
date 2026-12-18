package studio.gooofy.arclight.features.library.domain

data class TextMatch(val start: Int, val length: Int)

internal data class TitleMatch(val score: Double, val highlight: TextMatch?)

internal fun matchTitle(title: String, query: String): TitleMatch? {
    val needle = NormalizedText(query).text
    if (needle.isEmpty()) return null
    val haystack = NormalizedText(title)
    return directMatch(haystack, needle) ?: typoMatch(haystack, needle)
}

private fun directMatch(haystack: NormalizedText, needle: String): TitleMatch? {
    val text = haystack.text
    val score = when {
        text == needle -> EXACT_SCORE
        text.startsWith(needle) -> PREFIX_SCORE
        haystack.wordStarts.any { text.startsWith(needle, it) } -> WORD_PREFIX_SCORE
        needle in text -> CONTAINS_SCORE
        else -> return null
    }
    val start = haystack.wordStarts.firstOrNull { text.startsWith(needle, it) } ?: text.indexOf(needle)
    return TitleMatch(score, haystack.highlight(start, needle.length))
}

private fun typoMatch(haystack: NormalizedText, needle: String): TitleMatch? {
    if (needle.length < TYPO_MIN_LENGTH) return null
    val allowedEdits = if (needle.length < TWO_TYPO_MIN_LENGTH) 1 else 2
    val text = haystack.text
    val best = haystack.wordStarts.flatMap { start ->
        (needle.length - 1..needle.length + 1)
            .filter { start + it <= text.length }
            .map { length -> Window(start, length, editDistance(text.substring(start, start + length), needle)) }
    }.minWithOrNull(compareBy({ it.edits }, { it.start })) ?: return null
    if (best.edits > allowedEdits) return null
    return TitleMatch(TYPO_SCORE - best.edits * TYPO_PENALTY, haystack.highlight(best.start, best.length))
}

private class Window(val start: Int, val length: Int, val edits: Int)

private class NormalizedText(source: String) {
    val text: String
    val wordStarts: List<Int>
    private val origins: List<Int>

    init {
        val kept = source.withIndex().filter { it.value.isLetterOrDigit() }
        text = kept.joinToString("") { it.value.lowercase() }
        origins = kept.map { it.index }
        wordStarts = origins.indices.filter { index ->
            val origin = origins[index]
            origin == 0 || !source[origin - 1].isLetterOrDigit()
        }
    }

    fun highlight(start: Int, length: Int): TextMatch {
        val first = origins[start]
        return TextMatch(first, origins[start + length - 1] - first + 1)
    }
}

private fun editDistance(a: String, b: String): Int {
    val d = Array(a.length + 1) { i -> IntArray(b.length + 1) { j -> if (i == 0) j else if (j == 0) i else 0 } }
    for (i in 1..a.length) {
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
        }
    }
    return d[a.length][b.length]
}

private const val EXACT_SCORE = 1.0
private const val PREFIX_SCORE = 0.9
private const val WORD_PREFIX_SCORE = 0.8
private const val CONTAINS_SCORE = 0.6
private const val TYPO_SCORE = 0.5
private const val TYPO_PENALTY = 0.1
private const val TYPO_MIN_LENGTH = 4
private const val TWO_TYPO_MIN_LENGTH = 7
