package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.title
import studio.gooofy.arclight.features.library.presentation.HomeSection
import studio.gooofy.arclight.features.library.presentation.episodeCode
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.isWatched
import studio.gooofy.arclight.features.library.presentation.landscapeArtUrl
import studio.gooofy.arclight.features.library.presentation.progressFraction
import studio.gooofy.arclight.features.library.presentation.timeLeftLabel
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.Filament
import studio.gooofy.arclight.ui.components.WatchedTick
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val WideCard = DpSize(200.dp, 112.5.dp)
private val PosterSize = DpSize(106.dp, 159.dp)
private val CardRadius = 11.dp
private val RowInset = TvSpace.content - TvSpace.rail

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvHomeRow(
    section: HomeSection,
    isCurrent: Boolean,
    entryItem: MediaItem?,
    entry: FocusRequester,
    onFocus: (MediaItem) -> Unit,
    onOpen: (MediaItem) -> Unit,
) {
    val isResume = section is HomeSection.ContinueWatching
    val isWide = isResume || (section as? HomeSection.Items)?.isLandscape == true
    Column(Modifier.padding(start = TvSpace.rail), Arrangement.spacedBy(14.dp)) {
        TvSectionTitle(section.row.title, Modifier.padding(start = RowInset), isCurrent)
        CompositionLocalProvider(LocalBringIntoViewSpec provides rememberPinnedStart(RowInset)) {
            LazyRow(
                contentPadding = PaddingValues(start = RowInset, end = TvSpace.edge),
                horizontalArrangement = Arrangement.spacedBy(TvSpace.card),
            ) {
                items(section.items, key = { it.key }) { item ->
                    TvCard(
                        item,
                        if (isWide) WideCard else PosterSize,
                        showsCaption = isWide,
                        Modifier.entersAt(entry, item.key == entryItem?.key).onFocusChanged { if (it.isFocused) onFocus(item) },
                        onOpen = { onOpen(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TvCard(item: MediaItem, size: DpSize, showsCaption: Boolean, modifier: Modifier, onOpen: () -> Unit) {
    Column(Modifier.width(size.width)) {
        TvPressable(onOpen, CardRadius, modifier.size(size), focusedContainer = Color.Transparent) { _ ->
            Artwork(
                if (showsCaption) item.landscapeArtUrl else item.portraitArtUrl,
                item.headline,
                Modifier.fillMaxSize(),
                CardRadius,
                collageUrls = item.collageUrls,
            ) {
                if (item.isWatched) WatchedTick(Modifier.align(Alignment.TopEnd).padding(6.dp))
                item.progressFraction?.let { Filament(it, Modifier.align(Alignment.BottomStart)) }
            }
        }
        if (showsCaption) CardCaption(item)
    }
}

@Composable
private fun CardCaption(item: MediaItem) {
    Column(Modifier.padding(top = 9.dp).height(36.dp)) {
        Text(item.headline, style = TvText.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val detail = listOfNotNull(item.episodeCode, item.timeLeftLabel).joinToString(", ").ifEmpty { item.year?.toString().orEmpty() }
        Text(detail, style = TvText.detail, color = ArclightTheme.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberPinnedStart(inset: Dp): BringIntoViewSpec {
    val pinned = with(LocalDensity.current) { inset.toPx() }
    return remember(pinned) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = offset - pinned
        }
    }
}
