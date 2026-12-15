package studio.gooofy.arclight.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.features.library.presentation.BrowseAction
import studio.gooofy.arclight.features.library.presentation.BrowseMode
import studio.gooofy.arclight.features.library.presentation.BrowseState
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel
import studio.gooofy.arclight.features.library.presentation.FilterChip
import studio.gooofy.arclight.features.library.presentation.directionLabel
import studio.gooofy.arclight.features.library.presentation.label
import studio.gooofy.arclight.features.library.presentation.qualityBadge
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.EpisodeRow
import studio.gooofy.arclight.ui.components.FilterChipLabel
import studio.gooofy.arclight.ui.components.FilterChips
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.MenuOption
import studio.gooofy.arclight.ui.components.OptionMenu
import studio.gooofy.arclight.ui.components.PosterCard
import studio.gooofy.arclight.ui.components.SelectableMenuItem
import studio.gooofy.arclight.ui.components.withHorizontal
import studio.gooofy.arclight.ui.theme.ArclightIcons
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
        if (state.modes.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                FilterChips(
                    state.modes.map { it to if (it == BrowseMode.Titles) title else "Collections" },
                    state.mode,
                    { viewModel.onAction(BrowseAction.SelectMode(it)) },
                )
            }
        }
        if (state.isFilterable) {
            item(span = { GridItemSpan(maxLineSpan) }) { LibraryFilterBar(state, viewModel::onAction) }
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
                    collageUrls = item.collageUrls,
                )
            }
        }
        if (state.items.isEmpty() && !state.isLoading && !state.filters.isEmpty) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Nothing here matches these filters.",
                    style = ArclightTheme.typography.body,
                    color = ArclightTheme.colors.muted,
                    modifier = Modifier.padding(horizontal = TitleInset),
                )
            }
        }
    }
}

@Composable
private fun LibraryFilterBar(state: BrowseState, onAction: (BrowseAction) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        SortMenu(state, onAction)
        state.filterChips.forEach { chip -> FilterMenu(chip, onAction) }
        if (!state.filters.isEmpty) {
            FilterChipLabel("Clear", isSelected = false, icon = ArclightIcons.X) { onAction(BrowseAction.ClearFilters) }
        }
    }
}

@Composable
private fun SortMenu(state: BrowseState, onAction: (BrowseAction) -> Unit) {
    var isExpanded by remember { mutableStateOf(false) }
    val select = { sort: ItemSort ->
        isExpanded = false
        onAction(BrowseAction.SelectSort(sort))
    }
    Box {
        FilterChipLabel(state.sort.field.label, isSelected = false, icon = ArclightIcons.Sort, showsChevron = true) { isExpanded = true }
        DropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }, containerColor = ArclightTheme.colors.surface) {
            state.sortFields.forEach { field ->
                SelectableMenuItem(field.label, isSelected = field == state.sort.field) { select(ItemSort(field)) }
            }
            HorizontalDivider(color = ArclightTheme.colors.line)
            state.sortDirections.forEach { sort ->
                SelectableMenuItem(sort.directionLabel, isSelected = sort == state.sort) { select(sort) }
            }
        }
    }
}

@Composable
private fun FilterMenu(chip: FilterChip, onAction: (BrowseAction) -> Unit) {
    val options = listOf(MenuOption<Int?>(null, "Any")) + chip.options.mapIndexed { index, label -> MenuOption<Int?>(index, label) }
    OptionMenu(options, chip.selectedIndex, { onAction(BrowseAction.SelectFilter(chip.kind, it)) }) { open ->
        FilterChipLabel(chip.label, isSelected = chip.isActive, showsChevron = true, onClick = open)
    }
}

private fun BrowseState.countLabel(): String? {
    val count = totalCount ?: return null
    val (singular, plural) = when (items.map { it.type }.distinct().singleOrNull()) {
        MediaItemType.Movie -> "movie" to "movies"
        MediaItemType.Series -> "show" to "shows"
        MediaItemType.Season -> "season" to "seasons"
        MediaItemType.Episode -> "episode" to "episodes"
        MediaItemType.Collection -> "collection" to "collections"
        MediaItemType.Playlist -> "playlist" to "playlists"
        else -> "item" to "items"
    }
    return "$count ${if (count == 1) singular else plural}"
}
