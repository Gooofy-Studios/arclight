package studio.gooofy.arclight.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.domain.LibrarySegment
import studio.gooofy.arclight.features.library.domain.RowPoster
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel
import studio.gooofy.arclight.features.library.presentation.HomeServerMenu
import studio.gooofy.arclight.features.library.presentation.LibraryTabAction
import studio.gooofy.arclight.features.library.presentation.LibraryTabState
import studio.gooofy.arclight.features.library.presentation.LibraryTabViewModel
import studio.gooofy.arclight.features.library.presentation.emptyState
import studio.gooofy.arclight.features.library.presentation.label
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.MenuOption
import studio.gooofy.arclight.ui.components.OptionMenu
import studio.gooofy.arclight.ui.components.WindowTier
import studio.gooofy.arclight.ui.components.PickerOption
import studio.gooofy.arclight.ui.components.PickerSheet
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.components.fadesTopEdge
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val MORE = -1

@Composable
fun LibraryScreen(
    viewModel: LibraryTabViewModel,
    browseViewModel: @Composable (LibrarySegment) -> BrowseViewModel,
    showsMediaBadges: Boolean,
    onOpenItem: (MediaItem) -> Unit,
    contentPadding: PaddingValues,
    onOpenFavorites: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val select = { index: Int -> viewModel.onAction(LibraryTabAction.Select(index)) }
    val pagerPosition = remember { mutableFloatStateOf(0f) }
    val window = LocalWindowLayout.current
    val showsSegments = state.segments.size > 1
    val segmentsInHeader = window.tier >= WindowTier.Medium
    LaunchedEffect(window.isTablet) { viewModel.onAction(LibraryTabAction.ChangeWidth(window.isTablet)) }
    Column(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
        Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.l), modifier = Modifier.padding(horizontal = window.cardInset)) {
            Row(
                Modifier.padding(end = window.titleInset),
                horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LargeTitle("Library", Modifier.weight(1f), inset = window.titleInset)
                if (segmentsInHeader && showsSegments) Segments(state, pagerPosition.takeUnless { state.isMoreSelected }, select, fillsWidth = false)
                state.serverMenu?.let { menu -> ServerMenu(menu, showsName = window.isTablet) { viewModel.onAction(LibraryTabAction.ChooseServer(it)) } }
                if (state.segment != null) PosterMenu(state) { viewModel.onAction(LibraryTabAction.SetPoster(it)) }
                if (state.hasFavorites) CircleButton(ArclightIcons.Heart, "Favorites", onOpenFavorites)
            }
            if (!segmentsInHeader && showsSegments) Segments(state, pagerPosition.takeUnless { state.isMoreSelected }, select)
        }
        val pages = state.pages
        if (pages.isEmpty()) {
            if (state.isLoading) {
                LibraryLoading(Modifier.fillMaxSize().padding(bottom = contentPadding.calculateBottomPadding()))
            }
        } else {
            AnimatedContent(
                state,
                transitionSpec = { slideBetweenMore(targetState.isMoreSelected) },
                contentKey = { it.isMoreSelected },
                label = "more",
            ) { shown ->
                SegmentPager(shown, shown.pages, browseViewModel, showsMediaBadges, onOpenItem, contentPadding, pagerPosition, select)
            }
        }
    }
}

@Composable
private fun ServerMenu(menu: HomeServerMenu, showsName: Boolean, onChoose: (String?) -> Unit) {
    if (showsName) return HomeServerButton(menu, onChoose = onChoose)
    val options = menu.options.map { MenuOption(it.sourceId, it.name) }
    CircleMenu(ArclightIcons.Server, "Server: ${menu.label}", options, menu.chosen, isActive = menu.chosen != null, onChoose)
}

@Composable
private fun PosterMenu(state: LibraryTabState, onSelect: (RowPoster) -> Unit) {
    val options = state.posterOptions.map { MenuOption(it, it.label) }
    CircleMenu(ArclightIcons.Layout, "Posters: ${state.poster.label}", options, state.poster, isActive = state.poster != RowPoster.Auto, onSelect)
}

@Composable
private fun <T> CircleMenu(icon: ImageVector, description: String, options: List<MenuOption<T>>, selection: T, isActive: Boolean, onSelect: (T) -> Unit) {
    OptionMenu(options, selection, onSelect) { open ->
        CircleButton(icon, description, open, tint = if (isActive) ArclightTheme.colors.accent else ArclightTheme.colors.text)
    }
}

@Composable
private fun SegmentPager(
    state: LibraryTabState,
    pages: List<Int>,
    browseViewModel: @Composable (LibrarySegment) -> BrowseViewModel,
    showsMediaBadges: Boolean,
    onOpenItem: (MediaItem) -> Unit,
    contentPadding: PaddingValues,
    position: MutableFloatState,
    onSelect: (Int) -> Unit,
) {
    val pagerState = rememberPagerState(pages.indexOf(state.selected).coerceAtLeast(0)) { pages.size }
    LaunchedEffect(pagerState, state.isMoreSelected) {
        if (state.isMoreSelected) return@LaunchedEffect
        snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction }.collect { position.floatValue = it }
    }
    LaunchedEffect(state.selected, pages) {
        val page = pages.indexOf(state.selected)
        if (page >= 0 && page != pagerState.currentPage) pagerState.animateScrollToPage(page)
    }
    LaunchedEffect(pagerState.settledPage) {
        pages.getOrNull(pagerState.settledPage)?.takeIf { it != state.selected }?.let(onSelect)
    }
    val layoutDirection = LocalLayoutDirection.current
    val gridPadding = PaddingValues(
        start = contentPadding.calculateStartPadding(layoutDirection),
        top = ArclightSpace.l,
        end = contentPadding.calculateEndPadding(layoutDirection),
        bottom = contentPadding.calculateBottomPadding(),
    )
    HorizontalPager(pagerState, Modifier.fillMaxSize().fadesTopEdge(opaqueFrom = ArclightSpace.l), key = { pages[it] }) { page ->
        val segment = pages.getOrNull(page)?.let(state.segments::getOrNull) ?: return@HorizontalPager
        val browse = browseViewModel(segment)
        val browseState by browse.state.collectAsStateWithLifecycle()
        BrowseGrid(browseState, browse::onAction, showsMediaBadges, onOpenItem, gridPadding, emptyState = segment.emptyState, poster = state.poster(segment)) {}
    }
}

private fun slideBetweenMore(intoMore: Boolean): ContentTransform {
    val direction = if (intoMore) 1 else -1
    return slideInHorizontally { it * direction } togetherWith slideOutHorizontally { -it * direction }
}

private val LibraryTabState.pages: List<Int>
    get() = if (isMoreSelected) listOf(selected) else pinned.map { it.index }

@Composable
private fun Segments(state: LibraryTabState, pagerPosition: MutableFloatState?, onSelect: (Int) -> Unit, fillsWidth: Boolean = true) {
    var showsMore by remember { mutableStateOf(false) }
    val options = state.pinned.map { it.index to it.segment.title } + listOfNotNull((MORE to state.moreLabel).takeIf { state.more.isNotEmpty() })
    SegmentedControl(
        options,
        if (state.isMoreSelected) MORE else state.selected,
        { if (it == MORE) showsMore = true else onSelect(it) },
        fillsWidth = fillsWidth,
        position = pagerPosition?.let { { it.floatValue } },
    )
    if (showsMore) {
        val options = state.more.map { PickerOption(it.segment.title, it.index == state.selected, icon = if (it.segment.emptyState.canCreateCollection) ArclightIcons.Layout else ArclightIcons.Lib) }
        PickerSheet("More libraries", options, onDismiss = { showsMore = false }) {
            showsMore = false
            onSelect(state.more[it].index)
        }
    }
}
