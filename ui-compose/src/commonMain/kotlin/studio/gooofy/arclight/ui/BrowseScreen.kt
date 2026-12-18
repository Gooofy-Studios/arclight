package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.features.library.presentation.BrowseAction
import studio.gooofy.arclight.features.library.presentation.BrowseState
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel
import studio.gooofy.arclight.features.library.presentation.FilterGroup
import studio.gooofy.arclight.features.library.presentation.FilterGroupKind
import studio.gooofy.arclight.features.library.presentation.FilterSheet
import studio.gooofy.arclight.features.library.presentation.SegmentEmptyState
import studio.gooofy.arclight.features.library.presentation.directionLabel
import studio.gooofy.arclight.features.library.presentation.isCollection
import studio.gooofy.arclight.features.library.presentation.label
import studio.gooofy.arclight.features.library.presentation.qualityBadge
import studio.gooofy.arclight.ui.components.BackBarScreen
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ArclightTextField
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.components.Chip
import studio.gooofy.arclight.ui.components.ChipGroup
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.EmptyState
import studio.gooofy.arclight.ui.components.EpisodeRow
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.PickerOption
import studio.gooofy.arclight.ui.components.PickerSheet
import studio.gooofy.arclight.ui.components.PosterCard
import studio.gooofy.arclight.ui.components.ScrollToTopButton
import studio.gooofy.arclight.ui.components.withHorizontal
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val PosterMinWidth = 104.dp
private const val SCROLLED_DOWN_ITEMS = 12
private val CollectionMinWidth = 150.dp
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
    BackBarScreen(onBack, contentPadding) { padding ->
        BrowseGrid(state, viewModel::onAction, showsMediaBadges, onOpenItem, padding) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LargeTitle(
                    title,
                    Modifier.padding(bottom = ArclightSpace.xs),
                    detail = state.countLabel.takeUnless { state.isFilterable },
                    inset = TitleInset,
                )
            }
        }
    }
}

@Composable
fun BrowseGrid(
    state: BrowseState,
    onAction: (BrowseAction) -> Unit,
    showsMediaBadges: Boolean,
    onOpenItem: (MediaItem) -> Unit,
    contentPadding: PaddingValues,
    emptyState: SegmentEmptyState? = null,
    showsScrollToTop: Boolean = false,
    header: LazyGridScope.() -> Unit,
) {
    var isNamingCollection by remember { mutableStateOf(false) }
    val isEpisodeList = state.items.isNotEmpty() && state.items.all { it.type == MediaItemType.Episode }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val isScrolledDown by remember { derivedStateOf { gridState.firstVisibleItemIndex > SCROLLED_DOWN_ITEMS } }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minimumColumnWidth(state.items, isEpisodeList)),
            modifier = Modifier.fillMaxSize(),
            state = gridState,
            contentPadding = contentPadding.withHorizontal(ArclightSpace.l),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isEpisodeList) ArclightSpace.s else ArclightSpace.xl),
        ) {
            header()
            if (state.isFilterable) {
                item(span = { GridItemSpan(maxLineSpan) }) { LibraryToolbar(state, onAction) }
            }
            state.error?.let { error ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(horizontal = TitleInset), verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
                        Text(error.userMessage, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted)
                        ArclightButton("Try again", onClick = { onAction(BrowseAction.Retry) }, style = ButtonStyle.Secondary)
                    }
                }
            }
            itemsIndexed(state.items, key = { _, item -> "${item.sourceId.value}/${item.id.value}" }) { index, item ->
                if (index == state.items.lastIndex) LaunchedEffect(index) { onAction(BrowseAction.LoadMore) }
                BrowseCell(item, isEpisodeList, showsMediaBadges) { onOpenItem(item) }
            }
            if (state.isEmpty) {
                item(span = { GridItemSpan(maxLineSpan) }) { EmptyBrowse(state, emptyState) { isNamingCollection = true } }
            }
        }
        ScrollToTopButton(
            showsScrollToTop && isScrolledDown,
            onClick = { scope.launch { gridState.animateScrollToItem(0) } },
            modifier = Modifier.align(Alignment.BottomStart).padding(start = ArclightSpace.l, bottom = contentPadding.calculateBottomPadding() + ArclightSpace.s),
        )
    }
    state.sheet?.let { FilterSheetView(it, onAction) }
    if (state.isSortOpen) {
        PickerSheet("Sort by", state.sortOptions.map { PickerOption(it.label, it.isSelected, subtitle = it.sort.directionLabel.takeIf { _ -> it.isSelected }) }, onDismiss = { onAction(BrowseAction.CloseSort) }) {
            onAction(BrowseAction.Sort(state.sortOptions[it].sort.field))
        }
    }
    if (isNamingCollection) {
        NewCollectionSheet(onDismiss = { isNamingCollection = false }) {
            isNamingCollection = false
            onAction(BrowseAction.CreateCollection(it))
        }
    }
}

@Composable
private fun EmptyBrowse(state: BrowseState, emptyState: SegmentEmptyState?, onNewCollection: () -> Unit) {
    when {
        !state.filters.isEmpty ->
            Text("Nothing here matches these filters.", style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted, modifier = Modifier.padding(horizontal = TitleInset))
        emptyState != null -> EmptyState(
            if (emptyState.canCreateCollection) ArclightIcons.Layout else ArclightIcons.Lib,
            emptyState.title,
            emptyState.message,
            Modifier.padding(top = 72.dp),
            actionTitle = "New collection".takeIf { emptyState.canCreateCollection },
            onAction = onNewCollection,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewCollectionSheet(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ArclightTheme.colors.bgRaised) {
        Column(Modifier.padding(ArclightSpace.l), verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl)) {
            Text("New collection", style = ArclightTheme.typography.title)
            ArclightTextField(name, { name = it }, label = "Name", placeholder = "Name")
            ArclightButton("Create", onClick = { onCreate(name) }, modifier = Modifier.fillMaxWidth(), enabled = name.isNotBlank())
        }
    }
}

private fun minimumColumnWidth(items: List<MediaItem>, isEpisodeList: Boolean): Dp = when {
    isEpisodeList -> EpisodeMinWidth
    items.isNotEmpty() && items.all { it.isCollection } -> CollectionMinWidth
    else -> PosterMinWidth
}

@Composable
private fun BrowseCell(item: MediaItem, isEpisodeList: Boolean, showsMediaBadges: Boolean, onClick: () -> Unit) {
    if (isEpisodeList) {
        EpisodeRow(item, onClick = onClick)
    } else {
        PosterCard(
            title = item.title,
            imageUrl = item.posterUrl,
            onClick = onClick,
            subtitle = item.year?.toString(),
            badge = item.qualityBadge.takeIf { showsMediaBadges },
            isWatched = item.userData.played,
            collageUrls = item.collageUrls,
            isCollection = item.isCollection,
            onLongClick = itemMenuOpener(item),
        )
    }
}

private val BrowseState.isEmpty: Boolean get() = items.isEmpty() && !isLoading && error == null

@Composable
private fun LibraryToolbar(state: BrowseState, onAction: (BrowseAction) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(state.countLabel.orEmpty(), style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted, maxLines = 1, modifier = Modifier.weight(1f))
        ToolbarPill(ArclightIcons.Sort, state.sort.field.label, onClick = { onAction(BrowseAction.OpenSort) })
        ToolbarPill(ArclightIcons.Hq, "Filter", count = state.filters.count, onClick = { onAction(BrowseAction.OpenFilters) })
    }
}

@Composable
private fun ToolbarPill(icon: ImageVector, text: String, count: Int = 0, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Row(
        Modifier
            .height(36.dp)
            .background(colors.surface, CircleShape)
            .border(1.dp, colors.line, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Text(text, style = ArclightTheme.typography.bodyStrong, maxLines = 1)
        if (count > 0) {
            Box(Modifier.defaultMinSize(19.dp, 19.dp).background(colors.accent, CircleShape), contentAlignment = Alignment.Center) {
                Text("$count", style = ArclightTheme.typography.caption, color = colors.onAccent)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheetView(sheet: FilterSheet, onAction: (BrowseAction) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = { onAction(BrowseAction.CloseFilters) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ArclightTheme.colors.bgRaised,
    ) {
        Row(Modifier.padding(horizontal = ArclightSpace.l), verticalAlignment = Alignment.CenterVertically) {
            Text("Filter", style = ArclightTheme.typography.title, modifier = Modifier.weight(1f))
            CircleButton(ArclightIcons.X, "Close", { onAction(BrowseAction.CloseFilters) })
        }
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(ArclightSpace.l),
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
        ) {
            FilterGroups(sheet.groups) { kind, index -> onAction(BrowseAction.ToggleFilter(kind, index)) }
        }
        Row(Modifier.padding(ArclightSpace.l), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
            ArclightButton("Reset", { onAction(BrowseAction.ResetFilters) }, Modifier.weight(1f), style = ButtonStyle.Secondary, enabled = sheet.canReset)
            ArclightButton(sheet.showLabel, { onAction(BrowseAction.ApplyFilters) }, Modifier.weight(1f))
        }
    }
}

@Composable
fun FilterGroups(groups: List<FilterGroup>, onToggle: (FilterGroupKind, Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl)) {
        groups.forEach { group ->
            ChipGroup(group.title, group.options.map { Chip(it.label, it.isSelected) }, onToggle = { onToggle(group.kind, it) })
        }
    }
}
