package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.HomeSection
import studio.gooofy.arclight.features.library.presentation.title

private val WideCard = 200.dp
private val PosterCard = 106.dp

@Composable
fun TvHomeRow(
    section: HomeSection,
    isCurrent: Boolean,
    entryItem: MediaItem?,
    entry: FocusRequester,
    onFocus: (MediaItem) -> Unit,
    onOpen: (MediaItem) -> Unit,
) {
    val isWide = section is HomeSection.ContinueWatching || (section as? HomeSection.Items)?.isLandscape == true
    TvRow(section.row.title, isCurrent, Modifier.padding(start = TvSpace.rail), inset = TvSpace.content - TvSpace.rail) {
        items(section.items, key = { it.key }) { item ->
            TvCard(
                item,
                onOpen,
                Modifier.entersAt(entry, item.key == entryItem?.key).onFocusChanged { if (it.isFocused) onFocus(item) },
                width = if (isWide) WideCard else PosterCard,
                isWide = isWide,
                caption = item.resumeCaption.takeIf { isWide },
                row = section.row,
            )
        }
    }
}
