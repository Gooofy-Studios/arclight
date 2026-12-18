package studio.gooofy.arclight.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import studio.gooofy.arclight.features.library.domain.TextMatch
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun highlighted(text: String, match: TextMatch?, color: Color = ArclightTheme.colors.text): AnnotatedString {
    val accent = ArclightTheme.colors.accent
    return buildAnnotatedString {
        withStyle(SpanStyle(color = color)) {
            if (match == null || match.start + match.length > text.length) {
                append(text)
            } else {
                append(text.substring(0, match.start))
                withStyle(SpanStyle(color = accent)) { append(text.substring(match.start, match.start + match.length)) }
                append(text.substring(match.start + match.length))
            }
        }
    }
}
