package studio.gooofy.arclight.android.tv

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeCopy
import studio.gooofy.arclight.features.library.presentation.HomeSection
import studio.gooofy.arclight.features.library.presentation.HomeState
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.ui.components.LoadingDial
import studio.gooofy.arclight.ui.components.fadesTopEdge
import studio.gooofy.arclight.ui.theme.ArclightTheme
import kotlin.time.Duration.Companion.milliseconds

private val RowsTop = 266.dp
private val RowsFade = 14.dp
private val LastRowSpace = 270.dp
private val FocusSettle = 180.milliseconds

@Composable
fun TvHomeScreen(viewModel: HomeViewModel, isMenuOpen: () -> Boolean, onOpen: (MediaItem) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val entry = rememberEntry()
    LaunchedEffect(state.sections.isEmpty(), state.isOffTheAir, state.isAwaitingRows) { if (!isMenuOpen()) entry.requestFocus() }
    TvPage(entry) {
        when {
            state.sections.isNotEmpty() -> HomeRows(state, entry, isMenuOpen, onOpen)
            state.isOffTheAir -> OffTheAir(state, entry) { viewModel.onAction(HomeAction.Retry) }
            state.isAwaitingRows -> Waiting(entry)
            else -> EmptyHome(entry) { viewModel.onAction(HomeAction.Refresh) }
        }
        val notice = state.toastNotice ?: state.outageNotice
        notice?.let { Text(it, Modifier.align(Alignment.TopEnd).padding(top = 52.dp, end = TvSpace.edge), style = TvText.detail, color = ArclightTheme.colors.muted) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeRows(state: HomeState, entry: FocusRequester, isMenuOpen: () -> Boolean, onOpen: (MediaItem) -> Unit) {
    var rowKey by rememberSaveable { mutableStateOf("") }
    var itemKey by rememberSaveable { mutableStateOf("") }
    val sections = state.sections
    val rowIndex = sections.indexOfFirst { it.key == rowKey }.coerceAtLeast(0)
    val items = sections[rowIndex].items
    val item = items.firstOrNull { it.key == itemKey } ?: items.first()
    val listState = rememberLazyListState()

    LaunchedEffect(sections[rowIndex].key, item.key) { if (!isMenuOpen()) entry.requestFocus() }
    LaunchedEffect(rowIndex) { listState.animateScrollToItem(rowIndex) }

    FocusedTitle(item)
    CompositionLocalProvider(LocalBringIntoViewSpec provides StaysPut) {
        LazyColumn(
            Modifier.fillMaxSize().padding(top = RowsTop).fadesTopEdge(opaqueFrom = RowsFade),
            listState,
            contentPadding = PaddingValues(top = RowsFade, bottom = LastRowSpace),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            itemsIndexed(sections, key = { _, section -> section.key }) { index, section ->
                TvHomeRow(
                    section,
                    isCurrent = index == rowIndex,
                    entryItem = item.takeIf { index == rowIndex },
                    entry = entry,
                    onFocus = {
                        rowKey = section.key
                        itemKey = it.key
                    },
                    onOpen = onOpen,
                )
            }
        }
    }
}

@Composable
private fun FocusedTitle(item: MediaItem) {
    var shown by remember { mutableStateOf(item) }
    LaunchedEffect(item) {
        delay(FocusSettle)
        shown = item
    }
    Crossfade(shown) {
        Box(Modifier.fillMaxSize()) {
            TvBackdrop(it, Modifier.align(Alignment.TopEnd))
            TvTitleInfo(it, Modifier.padding(start = TvSpace.content, top = 56.dp))
        }
    }
}

@Composable
private fun BoxScope.Waiting(entry: FocusRequester) {
    Column(Modifier.align(Alignment.Center).entersAt(entry).focusable(), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        LoadingDial()
        Text(HomeCopy.LOADING_TITLE, style = TvText.section)
        Text(HomeCopy.LOADING_MESSAGE, style = TvText.overview, color = ArclightTheme.colors.muted)
    }
}

@Composable
private fun BoxScope.OffTheAir(state: HomeState, entry: FocusRequester, onRetry: () -> Unit) {
    Column(Modifier.align(Alignment.Center), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        TvHeading(HomeCopy.OFF_THE_AIR, state.offTheAirNotice, alignment = Alignment.CenterHorizontally)
        TvButton(HomeCopy.TRY_AGAIN, onRetry, Modifier.entersAt(entry), isLoading = state.isRetrying)
    }
}

@Composable
private fun BoxScope.EmptyHome(entry: FocusRequester, onRefresh: () -> Unit) {
    Column(Modifier.align(Alignment.Center), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        TvHeading("Nothing here yet", "Movies and shows you add to your server appear here.", alignment = Alignment.CenterHorizontally)
        TvButton("Refresh", onRefresh, Modifier.entersAt(entry))
    }
}

internal val HomeSection.key: String get() = row.toString()

internal val MediaItem.key: String get() = "${sourceId.value}/${id.value}"

@OptIn(ExperimentalFoundationApi::class)
private object StaysPut : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}
