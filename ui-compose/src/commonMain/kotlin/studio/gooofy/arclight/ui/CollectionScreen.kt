package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.CollectionState
import studio.gooofy.arclight.features.library.presentation.CollectionViewModel
import studio.gooofy.arclight.features.library.presentation.qualityBadge
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.PosterCard
import studio.gooofy.arclight.ui.components.PosterFan
import studio.gooofy.arclight.ui.components.withHorizontal
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val PosterMinWidth = 104.dp
private val FanHeight = 300.dp
private const val BACKDROP_ALPHA = 0.55f

@Composable
fun CollectionScreen(
    viewModel: CollectionViewModel,
    showsMediaBadges: Boolean,
    onOpenItem: (MediaItem) -> Unit,
    onPlay: (MediaItem) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        (state as? CollectionState.Ready)?.backdropUrl?.let { url ->
            Artwork(url, null, Modifier.fillMaxWidth().aspectRatio(3f / 4f).blur(30.dp).alpha(BACKDROP_ALPHA), radius = 0.dp)
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(PosterMinWidth),
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding.withHorizontal(ArclightSpace.l),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { Row { CircleButton(ArclightIcons.ArrowBack, "Back", onBack) } }
            when (val current = state) {
                CollectionState.Loading -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.padding(top = ArclightSpace.xxl), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = ArclightTheme.colors.accent) }
                }
                is CollectionState.Failed -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(current.error.userMessage, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted)
                }
                is CollectionState.Ready -> collection(current, showsMediaBadges, onOpenItem, onPlay)
            }
        }
    }
}

private fun LazyGridScope.collection(state: CollectionState.Ready, showsMediaBadges: Boolean, onOpenItem: (MediaItem) -> Unit, onPlay: (MediaItem) -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }) { CollectionHeader(state, onPlay) }
    items(state.items, key = { it.id.value }) { item ->
        PosterCard(
            title = item.title,
            imageUrl = item.posterUrl,
            onClick = { onOpenItem(item) },
            subtitle = item.year?.toString(),
            badge = item.qualityBadge.takeIf { showsMediaBadges },
            isWatched = item.userData.played,
            onLongClick = itemMenuOpener(item),
        )
    }
}

@Composable
private fun CollectionHeader(state: CollectionState.Ready, onPlay: (MediaItem) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
        PosterFan(state.collagePosters, Modifier.fillMaxWidth().height(FanHeight))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
            Text("Collection", style = ArclightTheme.typography.bodyStrong, color = ArclightTheme.colors.accent)
            Text(state.collection.title, style = ArclightTheme.typography.largeTitle, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.m)) {
                state.facts.forEach { Text(it, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted) }
            }
        }
        val next = state.next
        val label = state.playLabel
        if (next != null && label != null) {
            ArclightButton(label, { onPlay(next) }, Modifier.fillMaxWidth(), icon = ArclightIcons.Play)
        }
    }
}
