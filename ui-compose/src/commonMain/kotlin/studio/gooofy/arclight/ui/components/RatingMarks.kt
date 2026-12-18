package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightLogos

private val MarkSize = 18.dp
private val ImdbHeight = 16.dp

@Composable
fun ImdbMark() {
    val logo = ArclightLogos.ImdbLogo
    Image(logo, contentDescription = null, modifier = Modifier.height(ImdbHeight).aspectRatio(logo.defaultWidth / logo.defaultHeight))
}

@Composable
fun TomatoMark(isFresh: Boolean) {
    Image(if (isFresh) ArclightLogos.TomatoFresh else ArclightLogos.TomatoRotten, contentDescription = null, modifier = Modifier.size(MarkSize))
}
