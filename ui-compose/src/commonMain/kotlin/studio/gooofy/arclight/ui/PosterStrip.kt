package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.isCollection
import studio.gooofy.arclight.features.library.presentation.qualityBadge
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.PosterCard
import studio.gooofy.arclight.ui.theme.ArclightSpace

internal val PosterWidth = 132.dp

@Composable
fun PosterStrip(
    items: List<MediaItem>,
    showsMediaBadges: Boolean,
    onOpenItem: (MediaItem) -> Unit,
    row: HomeRow? = null,
    visibleCount: Int? = null,
) {
    val window = LocalWindowLayout.current
    val inset = if (visibleCount == null) ArclightSpace.l else window.cardInset
    val spacing = if (visibleCount == null) ArclightSpace.s else ArclightSpace.l
    val posterWidth = visibleCount?.let { (window.width - inset * 2 - spacing * (it - 1)) / it } ?: PosterWidth
    LazyRow(
        contentPadding = PaddingValues(start = inset, end = inset, top = ArclightSpace.s),
        horizontalArrangement = Arrangement.spacedBy(spacing),
    ) {
        items(items, key = { "${it.sourceId.value}/${it.id.value}" }) { item ->
            PosterCard(
                title = item.headline,
                imageUrl = item.posterUrl,
                onClick = { onOpenItem(item) },
                modifier = Modifier.width(posterWidth),
                subtitle = item.year?.toString(),
                badge = item.qualityBadge.takeIf { showsMediaBadges },
                isWatched = item.userData.played,
                collageUrls = item.collageUrls,
                isCollection = item.isCollection,
                onLongClick = itemMenuOpener(item, row),
            )
        }
    }
}
