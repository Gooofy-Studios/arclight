package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.features.library.presentation.PlaylistState
import studio.gooofy.arclight.features.library.presentation.PlaylistViewModel
import studio.gooofy.arclight.features.library.presentation.playLabel
import studio.gooofy.arclight.features.library.presentation.playlistDetail
import studio.gooofy.arclight.features.library.presentation.playlistTitle
import studio.gooofy.arclight.features.library.presentation.resumeFraction
import studio.gooofy.arclight.features.library.presentation.summary
import studio.gooofy.arclight.ui.components.BackBarScreen
import studio.gooofy.arclight.ui.components.EpisodeRow
import studio.gooofy.arclight.ui.components.GlassPlayButton
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.withHorizontal
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val PlaylistMaxWidth = 640.dp
private val TitleInset = ArclightSpace.xl - ArclightSpace.l

@Composable
fun PlaylistScreen(
    viewModel: PlaylistViewModel,
    title: String,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val width = Modifier.widthIn(max = PlaylistMaxWidth).fillMaxWidth()
    BackBarScreen(onBack, contentPadding) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = padding.withHorizontal(ArclightSpace.l),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        ) {
            item {
                LargeTitle(title, width.padding(bottom = ArclightSpace.xs), detail = (state as? PlaylistState.Ready)?.summary, inset = TitleInset)
            }
            when (val current = state) {
                PlaylistState.Loading -> Unit
                is PlaylistState.Failed -> item {
                    Text(current.error.userMessage, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted, modifier = width)
                }
                is PlaylistState.Ready -> playlist(current, width, onPlay)
            }
        }
    }
}

private fun LazyListScope.playlist(state: PlaylistState.Ready, width: Modifier, onPlay: (MediaItem, PlaybackStart) -> Unit) {
    val start = state.startItem
    val label = state.playLabel
    if (start != null && label != null) {
        item { Box(width.padding(bottom = ArclightSpace.m)) { GlassPlayButton(label.title, label.detail, start.resumeFraction) { onPlay(start, state.start) } } }
    }
    itemsIndexed(state.items) { index, item ->
        EpisodeRow(
            item,
            onClick = { onPlay(item, state.start) },
            modifier = width,
            isCurrent = item == start,
            title = item.playlistTitle(index),
            detail = item.playlistDetail,
        )
    }
}
