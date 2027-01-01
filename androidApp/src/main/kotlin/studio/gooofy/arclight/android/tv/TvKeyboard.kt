package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val KeyGap = 5.dp
private val RowGap = 6.dp
private val KeyRadius = 9.dp
private const val ENTRY_KEY = 'g'

@Composable
fun TvKeyboard(
    text: String,
    onTextChange: (String) -> Unit,
    kind: TvKeyboardKind,
    width: Dp,
    keyHeight: Dp,
    entry: FocusRequester,
    modifier: Modifier = Modifier,
) {
    var isShifted by remember { mutableStateOf(false) }
    var showsSymbols by remember { mutableStateOf(false) }
    val column = (width - KeyGap * (KEYBOARD_COLUMNS - 1)) / KEYBOARD_COLUMNS
    fun span(columns: Int) = column * columns + KeyGap * (columns - 1)
    fun press(key: TvKey) {
        when (key) {
            is TvKey.Character -> {
                onTextChange(text + key.value.shifted(isShifted))
                isShifted = false
            }
            is TvKey.Space -> onTextChange("$text ")
            is TvKey.Backspace -> onTextChange(text.dropLast(1))
            is TvKey.Clear -> onTextChange("")
            is TvKey.Shift -> isShifted = !isShifted
            is TvKey.Symbols -> showsSymbols = !showsSymbols
        }
    }
    Column(modifier, Arrangement.spacedBy(RowGap)) {
        keyboardRows(kind, showsSymbols).forEach { row ->
            Row(Modifier.padding(start = (column + KeyGap) * row.indent), Arrangement.spacedBy(KeyGap)) {
                row.keys.forEach { key ->
                    TvPressable(
                        { press(key) },
                        KeyRadius,
                        Modifier.width(span(key.columns)).height(keyHeight).entersAt(entry, key.isEntry(showsSymbols)),
                        container = ArclightTheme.colors.raised,
                    ) { isFocused -> KeyFace(key, isShifted, showsSymbols, if (isFocused) ArclightTheme.colors.onAccent else ArclightTheme.colors.text) }
                }
            }
        }
    }
}

@Composable
private fun KeyFace(key: TvKey, isShifted: Boolean, showsSymbols: Boolean, tint: Color) {
    when (key) {
        is TvKey.Character -> Text(key.value.shifted(isShifted).toString(), style = TvText.key, color = tint)
        is TvKey.Space -> WordKey("Space", tint)
        is TvKey.Clear -> WordKey("Clear", tint)
        is TvKey.Symbols -> WordKey(if (showsSymbols) "abc" else "#+=", tint)
        is TvKey.Backspace -> Icon(ArclightIcons.Backspace, "Backspace", Modifier.size(17.dp), tint)
        is TvKey.Shift -> Icon(ShiftIcon, if (isShifted) "Shift, on" else "Shift", Modifier.size(17.dp), if (isShifted && tint != ArclightTheme.colors.onAccent) ArclightTheme.colors.accent else tint)
    }
}

@Composable
private fun WordKey(text: String, tint: Color) = Text(text, style = TvText.cardTitle, color = tint)

private fun TvKey.isEntry(showsSymbols: Boolean) = if (showsSymbols) this is TvKey.Symbols else this == TvKey.Character(ENTRY_KEY)

private fun Char.shifted(isShifted: Boolean) = if (isShifted) uppercaseChar() else this

private val ShiftIcon = ImageVector.Builder("Shift", 24.dp, 24.dp, 24f, 24f).path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineJoin = StrokeJoin.Round) {
    moveTo(12f, 4f)
    lineTo(4f, 12.5f)
    horizontalLineToRelative(4f)
    verticalLineTo(20f)
    horizontalLineToRelative(8f)
    verticalLineToRelative(-7.5f)
    horizontalLineToRelative(4f)
    close()
}.build()
