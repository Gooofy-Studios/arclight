package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val DotSize = 6.dp
private val CurrentDotWidth = 18.dp

@Composable
fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.semantics { contentDescription = "Page ${current + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(count) { page ->
            val isCurrent = page == current
            val width by animateDpAsState(if (isCurrent) CurrentDotWidth else DotSize)
            Box(
                Modifier
                    .size(width, DotSize)
                    .background(if (isCurrent) ArclightTheme.colors.accent else ArclightTheme.colors.line, CircleShape),
            )
        }
    }
}
