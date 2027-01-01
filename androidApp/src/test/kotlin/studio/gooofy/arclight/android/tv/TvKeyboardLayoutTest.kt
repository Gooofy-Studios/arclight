package studio.gooofy.arclight.android.tv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TvKeyboardLayoutTest {
    private val pages = listOf(
        keyboardRows(TvKeyboardKind.Search, showsSymbols = false),
        keyboardRows(TvKeyboardKind.Full, showsSymbols = false),
        keyboardRows(TvKeyboardKind.Full, showsSymbols = true),
    )

    @Test
    fun rowsStartWithNumbersAndFitTheGrid() = pages.forEach { rows ->
        assertEquals("1234567890", rows.first().text)
        rows.forEach { row -> assertTrue(row.indent + row.keys.sumOf { it.columns } <= KEYBOARD_COLUMNS, row.toString()) }
    }

    @Test
    fun fullKeyboardTypesEveryAsciiCharacter() {
        val typed = pages.drop(1).flatten().joinToString("") { it.text }
        val reachable = (typed + typed.uppercase() + " ").toSet()
        assertEquals(emptySet(), (' '..'~').toSet() - reachable)
    }

    private val TvKeyRow.text: String get() = keys.filterIsInstance<TvKey.Character>().joinToString("") { it.value.toString() }
}
