package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.features.library.domain.RowPoster
import studio.gooofy.arclight.features.library.domain.isLandscape
import studio.gooofy.arclight.features.library.presentation.landscapeArtUrl
import studio.gooofy.arclight.ui.components.fadesTopEdge

private const val POSTER_COLUMNS = 6
private const val WIDE_COLUMNS = 4
private val PosterGap = 18.8.dp
private val ToolsTop = 73.dp
private val GridTop = 109.dp

@Composable
fun TvGridPage(title: String, start: Dp, tools: @Composable RowScope.() -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(top = GridTop).fadesTopEdge(opaqueFrom = TvSpace.ring), content = content)
        Text(title, Modifier.padding(start = start, top = TvSpace.top, end = 180.dp), style = TvText.heading, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(
            Modifier.fillMaxWidth().padding(start = start - TvSpace.ring, top = ToolsTop, end = TvSpace.edge),
            Arrangement.spacedBy(9.dp),
            Alignment.CenterVertically,
            content = tools,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvGrid(
    items: List<MediaItem>,
    onOpen: (MediaItem) -> Unit,
    focus: TvFocusMemory,
    start: Dp,
    poster: RowPoster = RowPoster.Portrait,
    caption: (Int, MediaItem) -> TvCaption = { _, item -> item.titleCaption },
    footer: LazyGridScope.() -> Unit = {},
) {
    val isEpisodes = items.isNotEmpty() && items.all { it.type == MediaItemType.Episode }
    val isWide = isEpisodes || poster.isLandscape(items)
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberPinnedStart(TvSpace.ring)) {
        LazyVerticalGrid(
            GridCells.Fixed(if (isWide) WIDE_COLUMNS else POSTER_COLUMNS),
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = start, top = TvSpace.ring, end = TvSpace.edge, bottom = TvSpace.top),
            horizontalArrangement = Arrangement.spacedBy(PosterGap),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(items, key = { _, item -> item.key }) { index, item ->
                TvCard(
                    item,
                    onOpen,
                    Modifier.remembered(focus, item.key, isDefault = index == 0),
                    isWide = isWide,
                    imageUrl = if (isEpisodes) item.thumbUrl ?: item.landscapeArtUrl else if (isWide) item.landscapeArtUrl else item.posterUrl,
                    caption = caption(index, item),
                )
            }
            footer()
        }
    }
}

@Composable
fun EntersWhenReady(focus: TvFocusMemory, fallback: FocusRequester, hasFallback: Boolean, isReady: Boolean, isMenuOpen: () -> Boolean = { false }) {
    var hasEntered by remember { mutableStateOf(false) }
    LaunchedEffect(hasFallback, isReady) {
        withFrameNanos {}
        if (hasEntered || isMenuOpen()) return@LaunchedEffect
        hasEntered = focus.entry.requestFocus()
        if (!hasEntered && hasFallback) fallback.requestFocus()
    }
}
