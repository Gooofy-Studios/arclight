package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightLogos
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val MarkSize = 18.dp
private val StarSize = 16.dp
private val ImdbHeight = 16.dp

@Composable
fun Rating(
    name: String,
    score: String,
    modifier: Modifier = Modifier,
    style: TextStyle = ArclightTheme.typography.body,
    spacing: Dp = 4.dp,
    mark: @Composable () -> Unit,
) {
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = "$name $score" },
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        mark()
        Text(score, style = style, color = ArclightTheme.colors.muted, maxLines = 1)
    }
}

@Composable
fun ServerRating(score: String, modifier: Modifier = Modifier, style: TextStyle = ArclightTheme.typography.body) {
    Rating("Rating", score, modifier, style) {
        Icon(ArclightIcons.Star, contentDescription = null, Modifier.size(StarSize), tint = ArclightTheme.colors.accent)
    }
}

@Composable
fun ImdbMark() {
    val logo = ArclightLogos.ImdbLogo
    Image(logo, contentDescription = null, modifier = Modifier.height(ImdbHeight).aspectRatio(logo.defaultWidth / logo.defaultHeight))
}

@Composable
fun TomatoMark(isFresh: Boolean) {
    Image(if (isFresh) ArclightLogos.TomatoFresh else ArclightLogos.TomatoRotten, contentDescription = null, modifier = Modifier.size(MarkSize))
}

@Composable
fun PopcornMark(isFresh: Boolean) {
    Image(if (isFresh) ArclightLogos.PopcornFresh else ArclightLogos.PopcornSpilled, contentDescription = null, modifier = Modifier.size(MarkSize))
}
