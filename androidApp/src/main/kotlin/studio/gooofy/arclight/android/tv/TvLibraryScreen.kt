package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.domain.LibrarySegment
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel
import studio.gooofy.arclight.features.library.presentation.HomeCopy
import studio.gooofy.arclight.features.library.presentation.LibraryTabAction
import studio.gooofy.arclight.features.library.presentation.LibraryTabState
import studio.gooofy.arclight.features.library.presentation.LibraryTabViewModel
import studio.gooofy.arclight.features.library.presentation.emptyState
import studio.gooofy.arclight.ui.theme.ArclightIcons

private val HeartTop = 20.dp
private val HeartEnd = 126.dp
private const val FAVORITES_KEY = "favorites"

@Composable
fun TvLibraryScreen(
    viewModel: LibraryTabViewModel,
    offTheAirNotice: String?,
    browseViewModel: @Composable (LibrarySegment) -> BrowseViewModel,
    isMenuOpen: () -> Boolean,
    onOpen: (MediaItem) -> Unit,
    onOpenFavorites: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = rememberTvFocus()
    val pills = rememberEntry()
    val segment = state.segment
    TvPage(focus.entry, fallback = pills) {
        if (segment == null) {
            val center = Modifier.align(Alignment.Center)
            val onRefresh = { viewModel.onAction(LibraryTabAction.Refresh) }
            when {
                state.isLoading -> TvLoading(pills, center)
                offTheAirNotice != null -> TvMessage(HomeCopy.OFF_THE_AIR, offTheAirNotice, center, HomeCopy.TRY_AGAIN, pills, onAction = onRefresh)
                else -> TvMessage("Nothing in your library yet", "Movies and shows you add to your server appear here.", center, "Refresh", pills, onAction = onRefresh)
            }
        } else {
            LibrarySegmentPage(state, segment, browseViewModel(segment), focus, pills, isMenuOpen, { viewModel.onAction(LibraryTabAction.Select(it)) }, onOpen)
        }
        if (state.hasFavorites) {
            TvCircleButton(
                ArclightIcons.Heart,
                "Favorites",
                onOpenFavorites,
                Modifier.align(Alignment.TopEnd).padding(top = HeartTop, end = HeartEnd).remembered(focus, FAVORITES_KEY),
                size = 34.dp,
            )
        }
    }
}

@Composable
private fun LibrarySegmentPage(
    state: LibraryTabState,
    segment: LibrarySegment,
    viewModel: BrowseViewModel,
    focus: TvFocusMemory,
    pills: FocusRequester,
    isMenuOpen: () -> Boolean,
    onSelect: (Int) -> Unit,
    onOpen: (MediaItem) -> Unit,
) {
    val browse by viewModel.state.collectAsStateWithLifecycle()
    TvGridPage(
        "Library",
        TvSpace.content,
        tools = {
            TvPills(state.segments.mapIndexed { index, it -> index to it.title }, state.selected, onSelect, Modifier.weight(1f).forgets(focus), pills)
            if (browse.isFilterable) BrowseTools(browse, viewModel::onAction, focus)
        },
    ) {
        key(segment.title) {
            BrowseContent(browse, viewModel::onAction, focus, pills, TvSpace.content, state.poster(segment), segment.emptyState.title, segment.emptyState.message, onOpen)
        }
    }
    EntersWhenReady(focus, pills, hasFallback = true, isReady = browse.items.isNotEmpty(), isMenuOpen)
    BrowsePanels(browse, viewModel::onAction)
}
