package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val TrackWidth = 96.dp
private val BarHeight = 4.dp

@Composable
fun ScrollBar(scrolled: Dp, contentWidth: Dp, visibleWidth: Dp, modifier: Modifier = Modifier) {
    if (contentWidth <= visibleWidth + 1.dp) return
    val visibleFraction = visibleWidth / contentWidth
    val progress = scrolled / (contentWidth - visibleWidth)
    val thumbWidth = maxOf(TrackWidth * visibleFraction.coerceAtMost(1f), BarHeight * 3)
    Box(modifier.size(TrackWidth, BarHeight).background(ArclightTheme.colors.line, CircleShape)) {
        Box(
            Modifier
                .offset(x = (TrackWidth - thumbWidth) * progress.coerceIn(0f, 1f))
                .size(thumbWidth, BarHeight)
                .background(ArclightTheme.colors.accent, CircleShape),
        )
    }
}
