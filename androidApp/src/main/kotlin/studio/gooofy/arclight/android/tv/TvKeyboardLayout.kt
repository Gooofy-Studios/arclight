package studio.gooofy.arclight.android.tv

enum class TvKeyboardKind { Search, Full }

sealed interface TvKey {
    val columns: Int

    data class Character(val value: Char, override val columns: Int = 2) : TvKey
    data class Shift(override val columns: Int = 3) : TvKey
    data class Backspace(override val columns: Int = 3) : TvKey
    data class Symbols(override val columns: Int = 3) : TvKey
    data class Space(override val columns: Int) : TvKey
    data class Clear(override val columns: Int) : TvKey
}

data class TvKeyRow(val keys: List<TvKey>, val indent: Int = 0)

const val KEYBOARD_COLUMNS = 20

fun keyboardRows(kind: TvKeyboardKind, showsSymbols: Boolean): List<TvKeyRow> = when {
    kind == TvKeyboardKind.Search -> letterRows + listOf(
        TvKeyRow(characters("zxcvbnm") + TvKey.Backspace(), indent = 3),
        TvKeyRow(listOf(TvKey.Space(13), TvKey.Clear(7))),
    )
    showsSymbols -> listOf(
        digits,
        TvKeyRow(characters("!#$%^&*()-")),
        TvKeyRow(characters("_=+[]{}\\|/")),
        TvKeyRow(characters(";:'\",<>?") + TvKey.Backspace(4)),
        TvKeyRow(listOf(TvKey.Symbols()) + characters("@`~") + TvKey.Space(4) + characters(".") + TvKey.Clear(5)),
    )
    else -> letterRows + listOf(
        TvKeyRow(listOf(TvKey.Shift()) + characters("zxcvbnm") + TvKey.Backspace()),
        TvKeyRow(listOf(TvKey.Symbols()) + characters("@") + TvKey.Space(8) + characters(".") + TvKey.Clear(5)),
    )
}

private val digits = TvKeyRow(characters("1234567890"))

private val letterRows = listOf(digits, TvKeyRow(characters("qwertyuiop")), TvKeyRow(characters("asdfghjkl"), indent = 1))

private fun characters(text: String): List<TvKey> = text.map { TvKey.Character(it) }
