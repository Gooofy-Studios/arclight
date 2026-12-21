package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.PosterWidth
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val PLACEHOLDER_DENSITY = 0.6f
private const val PLACEHOLDER_ALPHA = 0.45f
private const val LOADING_POSTERS = 4

@Composable
fun StaticPlaceholder(modifier: Modifier = Modifier, seed: Int = 5) {
    Box(modifier.background(ArclightTheme.colors.surface)) {
        StaticTexture(Modifier.fillMaxSize(), density = PLACEHOLDER_DENSITY, alpha = PLACEHOLDER_ALPHA, seed = seed)
    }
}

@Composable
fun LoadingPosters(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = ArclightSpace.l), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        repeat(LOADING_POSTERS) { index -> LoadingPoster(seed = index + 5) }
    }
}

@Composable
private fun LoadingPoster(seed: Int) {
    Column(Modifier.width(PosterWidth), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        StaticPlaceholder(Modifier.fillMaxWidth().aspectRatio(POSTER_RATIO).clip(RoundedCornerShape(ArclightRadius.m)), seed)
        Spacer(Modifier.height(4.dp))
        LoadingBar(PosterWidth * 0.7f, 9.dp)
        LoadingBar(PosterWidth * 0.45f, 7.dp)
    }
}

@Composable
private fun LoadingBar(width: Dp, height: Dp) {
    Box(Modifier.width(width).height(height).clip(CircleShape).background(ArclightTheme.colors.raised))
}
