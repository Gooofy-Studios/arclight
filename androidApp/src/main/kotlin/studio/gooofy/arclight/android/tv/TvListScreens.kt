package studio.gooofy.arclight.android.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.features.library.presentation.CollectionAction
import studio.gooofy.arclight.features.library.presentation.CollectionState
import studio.gooofy.arclight.features.library.presentation.CollectionViewModel
import studio.gooofy.arclight.features.library.presentation.PersonState
import studio.gooofy.arclight.features.library.presentation.PersonViewModel
import studio.gooofy.arclight.features.library.presentation.PlayLabel
import studio.gooofy.arclight.features.library.presentation.PlaylistAction
import studio.gooofy.arclight.features.library.presentation.PlaylistState
import studio.gooofy.arclight.features.library.presentation.PlaylistViewModel
import studio.gooofy.arclight.features.library.presentation.facts
import studio.gooofy.arclight.features.library.presentation.playLabel
import studio.gooofy.arclight.features.library.presentation.playlistDetail
import studio.gooofy.arclight.features.library.presentation.playlistTitle
import studio.gooofy.arclight.features.library.presentation.summary
import studio.gooofy.arclight.ui.theme.ArclightIcons

private const val PLAY_KEY = "play"

@Composable
fun TvCollectionScreen(viewModel: CollectionViewModel, onPlay: (MediaItem) -> Unit, onOpen: (MediaItem) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        CollectionState.Loading -> TvListPage("Collection", null, null)
        is CollectionState.Failed -> TvListPage("Collection", null, null, error = current.error) { viewModel.onAction(CollectionAction.Refresh) }
        is CollectionState.Ready -> {
            val next = current.next
            val play = current.playLabel?.takeIf { next != null }?.let { PlayLabel(it, null) }
            TvListPage(current.collection.title, current.facts.joinToString(", "), current.items, play, { next?.let(onPlay) }, onOpen)
        }
    }
}

@Composable
fun TvPlaylistScreen(viewModel: PlaylistViewModel, title: String, onPlay: (MediaItem, PlaybackStart) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        PlaylistState.Loading -> TvListPage(title, null, null)
        is PlaylistState.Failed -> TvListPage(title, null, null, error = current.error) { viewModel.onAction(PlaylistAction.Refresh) }
        is PlaylistState.Ready -> TvListPage(
            title,
            current.summary,
            current.items,
            current.playLabel,
            { current.startItem?.let { onPlay(it, current.start) } },
            { onPlay(it, current.start) },
            caption = { index, item -> TvCaption(item.playlistTitle(index), item.playlistDetail) },
        )
    }
}

@Composable
fun TvPersonScreen(viewModel: PersonViewModel, onOpen: (MediaItem) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        PersonState.Loading -> TvListPage("", null, null)
        is PersonState.Failed -> TvListPage("", null, null, error = current.error)
        is PersonState.Ready -> TvListPage(current.person.name, current.facts.joinToString(", "), current.movies + current.shows, onOpen = onOpen)
    }
}

@Composable
private fun TvListPage(
    title: String,
    detail: String?,
    items: List<MediaItem>?,
    play: PlayLabel? = null,
    onPlay: () -> Unit = {},
    onOpen: (MediaItem) -> Unit = {},
    caption: (Int, MediaItem) -> TvCaption = { _, item -> item.titleCaption },
    error: AppError? = null,
    onRetry: (() -> Unit)? = null,
) {
    val focus = rememberTvFocus()
    val fallback = rememberEntry()
    TvPage(focus.entry, fallback = fallback) {
        TvGridPage(
            title,
            TvSpace.edge,
            tools = {
                TvGridDetail(detail)
                play?.let { TvButton(it.title, onPlay, Modifier.remembered(focus, PLAY_KEY), ArclightIcons.Play, detail = it.detail) }
            },
        ) {
            val center = Modifier.align(Alignment.Center)
            when {
                error != null -> TvMessage("Can't load this right now", error.userMessage, center, "Try again".takeIf { onRetry != null }, fallback) { onRetry?.invoke() }
                items == null -> TvLoading(fallback, center)
                items.isEmpty() -> TvMessage("Nothing here yet", null, center)
                else -> TvGrid(items, onOpen, focus, TvSpace.edge, caption = caption)
            }
        }
    }
    EntersWhenReady(focus, fallback, hasFallback = onRetry != null, isReady = !items.isNullOrEmpty())
}
