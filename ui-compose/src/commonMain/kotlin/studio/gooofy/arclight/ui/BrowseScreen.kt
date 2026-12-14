package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.features.library.presentation.BrowseAction
import studio.gooofy.arclight.features.library.presentation.BrowseState
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel
import studio.gooofy.arclight.features.library.presentation.qualityBadge
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.EpisodeRow
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.PosterCard
import studio.gooofy.arclight.ui.components.withHorizontal
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val PosterMinWidth = 150.dp
private val EpisodeMinWidth = 340.dp
private val TitleInset = ArclightSpace.xl - ArclightSpace.l

@Composable
fun BrowseScreen(
    viewModel: BrowseViewModel,
    title: String,
    showsMediaBadges: Boolean,
    onOpenItem: (MediaItem) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isEpisodeList = state.items.isNotEmpty() && state.items.all { it.type == MediaItemType.Episode }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(if (isEpisodeList) EpisodeMinWidth else PosterMinWidth),
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding.withHorizontal(ArclightSpace.l),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(if (isEpisodeList) ArclightSpace.s else ArclightSpace.xl),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            LargeTitle(title, Modifier.padding(bottom = ArclightSpace.xs), detail = state.countLabel(), onBack = onBack, inset = TitleInset)
        }
        state.error?.let { error ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(horizontal = TitleInset), verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
                    Text(error.userMessage, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted)
                    ArclightButton("Try again", onClick = { viewModel.onAction(BrowseAction.Retry) }, style = ButtonStyle.Secondary)
                }
            }
        }
        itemsIndexed(state.items, key = { _, item -> item.id.value }) { index, item ->
            if (index == state.items.lastIndex) LaunchedEffect(index) { viewModel.onAction(BrowseAction.LoadMore) }
            if (isEpisodeList) {
                EpisodeRow(item, onClick = { onOpenItem(item) })
            } else {
                PosterCard(
                    title = item.title,
                    imageUrl = item.posterUrl,
                    onClick = { onOpenItem(item) },
                    subtitle = item.year?.toString(),
                    badge = item.qualityBadge.takeIf { showsMediaBadges },
                    isWatched = item.userData.played,
                )
            }
        }
    }
}

private fun BrowseState.countLabel(): String? {
    val count = totalCount ?: return null
    val (singular, plural) = when (items.map { it.type }.distinct().singleOrNull()) {
        MediaItemType.Movie -> "movie" to "movies"
        MediaItemType.Series -> "show" to "shows"
        MediaItemType.Season -> "season" to "seasons"
        MediaItemType.Episode -> "episode" to "episodes"
        else -> "item" to "items"
    }
    return "$count ${if (count == 1) singular else plural}"
}
