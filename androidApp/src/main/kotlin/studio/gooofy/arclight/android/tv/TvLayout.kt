package studio.gooofy.arclight.android.tv

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.gooofy.arclight.ui.theme.ArclightTheme

object TvSpace {
    val edge = 48.dp
    val top = 27.dp
    val content = 80.dp
    val rail = 66.dp
    val card = 16.dp
    val ring = 14.dp
}

object TvText {
    val heading: TextStyle @Composable get() = ArclightTheme.typography.largeTitle.copy(fontSize = 29.sp, lineHeight = 32.sp)
    val panel: TextStyle @Composable get() = ArclightTheme.typography.title.copy(fontSize = 22.sp, lineHeight = 25.sp)
    val episode: TextStyle @Composable get() = ArclightTheme.typography.title.copy(fontSize = 23.sp, lineHeight = 25.sp)
    val section: TextStyle @Composable get() = ArclightTheme.typography.section.copy(fontSize = 19.sp, lineHeight = 21.sp)
    val control: TextStyle @Composable get() = ArclightTheme.typography.button.copy(fontSize = 14.5.sp)
    val key: TextStyle @Composable get() = ArclightTheme.typography.button.copy(fontSize = 16.sp)
    val overview: TextStyle @Composable get() = ArclightTheme.typography.body.copy(fontSize = 14.sp, lineHeight = 21.sp)
    val cardTitle: TextStyle @Composable get() = ArclightTheme.typography.bodyStrong.copy(fontSize = 13.5.sp, lineHeight = 18.sp)
    val detail: TextStyle @Composable get() = ArclightTheme.typography.caption.copy(fontWeight = FontWeight.Normal)
    val label: TextStyle @Composable get() = ArclightTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.7.sp)
    val chip: TextStyle @Composable get() = ArclightTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
}
