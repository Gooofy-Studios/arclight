package studio.gooofy.arclight.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.ui.components.Backdrop
import studio.gooofy.arclight.ui.components.SectionHeader
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val BackdropHeight = 470.dp
private const val BACKDROP_ALPHA = 0.7f
private const val OVERVIEW_LINES = 5

@Composable
internal fun Overview(text: String) {
    var isExpanded by remember { mutableStateOf(false) }
    var overflows by remember { mutableStateOf(false) }
    val toggle = Modifier.clickable(enabled = overflows || isExpanded, role = Role.Button) { isExpanded = !isExpanded }
    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        Text(
            text,
            style = ArclightTheme.typography.body,
            maxLines = if (isExpanded) Int.MAX_VALUE else OVERVIEW_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!isExpanded) overflows = it.hasVisualOverflow },
            modifier = toggle,
        )
        if (overflows || isExpanded) {
            Text(
                if (isExpanded) "Less" else "More",
                style = ArclightTheme.typography.bodyStrong,
                color = ArclightTheme.colors.accent,
                modifier = toggle,
            )
        }
    }
}

@Composable
internal fun PosterRow(title: String, items: List<MediaItem>, showsMediaBadges: Boolean, onOpenItem: (MediaItem) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        SectionHeader(title, inset = 0.dp)
        Box(Modifier.bleedsHorizontally(ArclightSpace.l)) {
            PosterStrip(items, showsMediaBadges, onOpenItem)
        }
    }
}

internal fun Modifier.bleedsHorizontally(inset: Dp): Modifier = layout { measurable, constraints ->
    val bleed = inset.roundToPx()
    val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + bleed * 2))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-bleed, 0) }
}

@Composable
internal fun BlurredBackdrop(imageUrl: String?) {
    Backdrop(imageUrl, Modifier.fillMaxWidth().height(BackdropHeight), alpha = BACKDROP_ALPHA, alwaysBlurs = true)
}
