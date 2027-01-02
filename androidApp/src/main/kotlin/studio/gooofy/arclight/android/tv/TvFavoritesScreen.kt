package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.features.library.presentation.FavoritesAction
import studio.gooofy.arclight.features.library.presentation.FavoritesSection
import studio.gooofy.arclight.features.library.presentation.FavoritesViewModel
import studio.gooofy.arclight.ui.components.fadesTopEdge

private val PosterWidth = 123.dp
private val RowsTop = 73.dp

@Composable
fun TvFavoritesScreen(viewModel: FavoritesViewModel, onOpen: (MediaItem) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = rememberTvFocus()
    val fallback = rememberEntry()
    val error = state.error
    val sections = state.sections
    TvPage(focus.entry, fallback = fallback) {
        when {
            sections.isNotEmpty() -> TvSections(
                sections.size,
                Modifier.padding(top = RowsTop - TvSpace.ring).fadesTopEdge(opaqueFrom = TvSpace.ring),
                PaddingValues(top = TvSpace.ring, bottom = TvSpace.top),
            ) { index, isCurrent -> FavoritesRow(sections[index], index == 0, isCurrent, focus, onOpen) }
            error != null -> TvMessage("Can't load your favorites", error.userMessage, Modifier.align(Alignment.Center), "Try again", fallback) { viewModel.onAction(FavoritesAction.Retry) }
            state.isLoading -> TvLoading(fallback, Modifier.align(Alignment.Center))
            else -> TvMessage(state.emptyTitle, state.emptyMessage, Modifier.align(Alignment.Center))
        }
        Text("Favorites", Modifier.padding(start = TvSpace.edge, top = TvSpace.top), style = TvText.heading)
    }
    EntersWhenReady(focus, fallback, hasFallback = error != null, isReady = sections.isNotEmpty())
}

@Composable
private fun FavoritesRow(section: FavoritesSection, isFirst: Boolean, isCurrent: Boolean, focus: TvFocusMemory, onOpen: (MediaItem) -> Unit) {
    TvRow(section.title, isCurrent) {
        itemsIndexed(section.items, key = { _, item -> item.key }) { index, item ->
            TvCard(
                item,
                onOpen,
                Modifier.remembered(focus, item.key, isDefault = isFirst && index == 0),
                PosterWidth,
                caption = if (item.type == MediaItemType.Episode) item.resumeCaption else item.titleCaption,
            )
        }
    }
}
