package studio.gooofy.arclight.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val BackdropHeight = 470.dp
private const val BACKDROP_ALPHA = 0.7f
private const val OVERVIEW_LINES = 5

@Composable
internal fun Overview(text: String) {
    var isExpanded by remember { mutableStateOf(false) }
    Text(
        text,
        style = ArclightTheme.typography.body,
        maxLines = if (isExpanded) Int.MAX_VALUE else OVERVIEW_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clickable(role = Role.Button) { isExpanded = !isExpanded }.animateContentSize(),
    )
}

@Composable
internal fun PosterRow(title: String, items: List<MediaItem>, showsMediaBadges: Boolean, onOpenItem: (MediaItem) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        Text(title, style = ArclightTheme.typography.section)
        Box(Modifier.layout { measurable, constraints ->
            val bleed = ArclightSpace.l.roundToPx()
            val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + bleed * 2))
            layout(constraints.maxWidth, placeable.height) { placeable.place(-bleed, 0) }
        }) {
            PosterStrip(items, showsMediaBadges, onOpenItem)
        }
    }
}

@Composable
internal fun BlurredBackdrop(imageUrl: String?) {
    val bg = ArclightTheme.colors.bg
    Box(Modifier.fillMaxWidth().height(BackdropHeight)) {
        AsyncImage(
            imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(28.dp).alpha(BACKDROP_ALPHA),
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(bg.copy(alpha = 0.2f), bg))))
    }
}
