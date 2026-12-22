package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.TitleListState
import studio.gooofy.arclight.features.library.presentation.TitleListViewModel
import studio.gooofy.arclight.ui.components.BackBarScreen
import studio.gooofy.arclight.ui.components.EmptyState
import studio.gooofy.arclight.ui.components.ErrorCard
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.LoadingPosters
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.TabletGridSpacing
import studio.gooofy.arclight.ui.components.TabletRowSpacing
import studio.gooofy.arclight.ui.components.withHorizontal
import studio.gooofy.arclight.ui.theme.ArclightSpace

@Composable
fun TitleListScreen(
    viewModel: TitleListViewModel,
    title: String,
    showsMediaBadges: Boolean,
    onOpenItem: (MediaItem) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val window = LocalWindowLayout.current
    BackBarScreen(onBack, contentPadding) { padding ->
        LazyVerticalGrid(
            columns = gridColumns(window, state.items, isEpisodeList = false),
            modifier = Modifier.fillMaxSize(),
            contentPadding = padding.withHorizontal(window.cardInset),
            horizontalArrangement = Arrangement.spacedBy(if (window.isTablet) TabletGridSpacing else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (window.isTablet) TabletRowSpacing else ArclightSpace.xl),
        ) {
            fullWidth { LargeTitle(title, detail = state.countLabel, inset = window.titleInset) }
            titles(state, showsMediaBadges, onOpenItem)
        }
    }
}

private fun LazyGridScope.titles(state: TitleListState, showsMediaBadges: Boolean, onOpenItem: (MediaItem) -> Unit) {
    val error = state.error
    when {
        state.isLoading -> fullWidth { LoadingPosters() }
        error != null -> fullWidth { ErrorCard(error.userMessage, Modifier.padding(horizontal = ArclightSpace.xl)) }
        state.isEmpty -> fullWidth { EmptyState(state.emptyTitle, state.emptyMessage) }
        else -> items(state.items, key = { "${it.sourceId.value}/${it.id.value}" }) { item ->
            BrowseCell(item, isEpisodeList = false, showsMediaBadges) { onOpenItem(item) }
        }
    }
}

private fun LazyGridScope.fullWidth(content: @Composable () -> Unit) = item(span = { GridItemSpan(maxLineSpan) }) { content() }
