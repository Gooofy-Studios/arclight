package studio.gooofy.arclight.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.BrowseAction
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel

@Composable
fun BrowseScreen(viewModel: BrowseViewModel, onOpenItem: (MediaItem) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    state.error?.let {
        Text(it.userMessage, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp).clickable { viewModel.onAction(BrowseAction.Retry) })
    }
    LazyVerticalGrid(columns = GridCells.Adaptive(120.dp), modifier = Modifier.padding(8.dp)) {
        itemsIndexed(state.items, key = { _, item -> item.id.value }) { index, item ->
            if (index == state.items.lastIndex) LaunchedEffect(index) { viewModel.onAction(BrowseAction.LoadMore) }
            Poster(item) { onOpenItem(item) }
        }
    }
}

@Composable
private fun Poster(item: MediaItem, onClick: () -> Unit) {
    Column(Modifier.padding(6.dp).clickable(onClick = onClick)) {
        AsyncImage(
            model = item.posterUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
        )
        Text(item.title, style = MaterialTheme.typography.bodySmall, maxLines = 2)
    }
}
