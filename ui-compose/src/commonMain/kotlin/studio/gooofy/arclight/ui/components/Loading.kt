package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.PosterWidth
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val MARK_SHARE = 0.28f
private const val MARK_ALPHA = 0.35f
private val LargestMark = 56.dp
private val LabelMinWidth = 96.dp
private val LabelMinHeight = 60.dp
private const val LOADING_POSTERS = 4

@Composable
fun ArtworkPlaceholder(modifier: Modifier = Modifier, isMissing: Boolean = false) {
    BoxWithConstraints(modifier.background(ArclightTheme.colors.surface), contentAlignment = Alignment.Center) {
        val markHeight = minOf(minOf(maxWidth, maxHeight) * MARK_SHARE, LargestMark)
        ArclightMark(Modifier.alpha(MARK_ALPHA).idleTear(), height = markHeight)
        if (isMissing && maxWidth >= LabelMinWidth && maxHeight >= LabelMinHeight) {
            Text(
                "No artwork",
                style = ArclightTheme.typography.caption,
                color = ArclightTheme.colors.muted,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = (maxHeight + markHeight) / 2 + ArclightSpace.xxs),
            )
        }
    }
}

@Composable
fun LoadingPosters(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = ArclightSpace.l).wrapContentWidth(Alignment.Start, unbounded = true).semantics { contentDescription = "Loading" }, horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        repeat(LOADING_POSTERS) { LoadingPoster() }
    }
}

@Composable
private fun LoadingPoster() {
    Column(Modifier.width(PosterWidth), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ArtworkPlaceholder(Modifier.fillMaxWidth().aspectRatio(POSTER_RATIO).clip(RoundedCornerShape(ArclightRadius.m)))
        Spacer(Modifier.height(4.dp))
        LoadingBar(PosterWidth * 0.7f, 9.dp)
        LoadingBar(PosterWidth * 0.45f, 7.dp)
    }
}

@Composable
private fun LoadingBar(width: Dp, height: Dp) {
    Box(Modifier.width(width).height(height).clip(CircleShape).background(ArclightTheme.colors.raised))
}
