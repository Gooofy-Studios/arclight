package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.domain.RowPoster
import studio.gooofy.arclight.features.library.presentation.BrowseAction
import studio.gooofy.arclight.features.library.presentation.BrowseState
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel
import studio.gooofy.arclight.features.library.presentation.FilterGroup
import studio.gooofy.arclight.features.library.presentation.FilterGroupKind
import studio.gooofy.arclight.features.library.presentation.FilterSheet
import studio.gooofy.arclight.features.library.presentation.directionLabel
import studio.gooofy.arclight.features.library.presentation.label
import studio.gooofy.arclight.ui.components.LoadingDial
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun TvBrowseScreen(viewModel: BrowseViewModel, title: String, onOpen: (MediaItem) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = rememberTvFocus()
    val fallback = rememberEntry()
    TvPage(focus.entry, fallback = fallback) {
        TvGridPage(
            title,
            TvSpace.edge,
            tools = {
                TvGridDetail(state.countLabel)
                if (state.isFilterable) BrowseTools(state, viewModel::onAction, focus)
            },
        ) { BrowseContent(state, viewModel::onAction, focus, fallback, TvSpace.edge, RowPoster.Portrait, "Nothing in $title yet", null, onOpen) { TvLoading(fallback, it) } }
    }
    EntersWhenReady(focus, fallback, hasFallback = true, isReady = state.items.isNotEmpty())
    BrowsePanels(state, viewModel::onAction)
}

@Composable
fun RowScope.TvGridDetail(text: String?) {
    Text(text.orEmpty(), Modifier.weight(1f).padding(start = TvSpace.ring), style = TvText.overview, color = ArclightTheme.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun BrowseTools(state: BrowseState, onAction: (BrowseAction) -> Unit, focus: TvFocusMemory) {
    TvTool(ArclightIcons.Sort, state.sort.field.label, { onAction(BrowseAction.OpenSort) }, Modifier.forgets(focus))
    TvTool(ArclightIcons.Hq, "Filter", { onAction(BrowseAction.OpenFilters) }, Modifier.forgets(focus), state.filters.count)
}

@Composable
fun BoxScope.BrowseContent(
    state: BrowseState,
    onAction: (BrowseAction) -> Unit,
    focus: TvFocusMemory,
    fallback: FocusRequester,
    start: Dp,
    poster: RowPoster,
    emptyTitle: String,
    emptyMessage: String?,
    onOpen: (MediaItem) -> Unit,
    loading: @Composable (Modifier) -> Unit = { LoadingDial(it) },
) {
    val error = state.error
    val center = Modifier.align(Alignment.Center)
    when {
        state.items.isNotEmpty() -> TvGrid(state.items, onOpen, focus, start, poster) {
            if (state.showsMoreFooter) item(span = { GridItemSpan(maxLineSpan) }, key = "loading-more") { LoadingMore(state.loadedCount, onAction) }
        }
        error != null -> TvMessage("Can't load this right now", error.userMessage, center, "Try again", fallback) { onAction(BrowseAction.Retry) }
        state.isLoading -> loading(center)
        !state.filters.isEmpty -> TvMessage("Nothing here matches these filters", null, center)
        else -> TvMessage(emptyTitle, emptyMessage, center)
    }
}

@Composable
private fun LoadingMore(loadedCount: Int, onAction: (BrowseAction) -> Unit) {
    LaunchedEffect(loadedCount) { onAction(BrowseAction.LoadMore) }
    LoadingDial(Modifier.height(64.dp))
}

@Composable
fun BrowsePanels(state: BrowseState, onAction: (BrowseAction) -> Unit) {
    if (state.isSortOpen) {
        val choices = state.sortOptions.map { TvChoice(it.label, it.sort.directionLabel.takeIf { _ -> it.isSelected }, isSelected = it.isSelected) }
        TvChoicePanel("Sort by", choices, { onAction(BrowseAction.CloseSort) }) { onAction(BrowseAction.Sort(state.sortOptions[it].sort.field)) }
    }
    state.sheet?.let { FilterPanel(it, onAction) }
}

@Composable
private fun FilterPanel(sheet: FilterSheet, onAction: (BrowseAction) -> Unit) {
    TvFilterPanel("Filter", sheet.groups, { kind, index -> onAction(BrowseAction.ToggleFilter(kind, index)) }, { onAction(BrowseAction.CloseFilters) }) {
        TvButton(sheet.showLabel, { onAction(BrowseAction.ApplyFilters) }, isPrimary = false)
        TvButton("Clear", { onAction(BrowseAction.ResetFilters) }, isPrimary = false, enabled = sheet.canReset)
    }
}

@Composable
fun TvFilterPanel(title: String, groups: List<FilterGroup>, onToggle: (FilterGroupKind, Int) -> Unit, onClose: () -> Unit, message: String? = null, actions: @Composable RowScope.() -> Unit) {
    val entry = rememberEntry()
    TvPanel(title, entry, onClose, message) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 16.dp), Arrangement.spacedBy(16.dp)) {
            groups.forEachIndexed { index, group -> FilterChips(group, entry.takeIf { index == 0 }) { onToggle(group.kind, it) } }
        }
        Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(10.dp), content = actions)
    }
}

@Composable
private fun FilterChips(group: FilterGroup, entry: FocusRequester?, onToggle: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(group.title.uppercase(), style = TvText.label, color = ArclightTheme.colors.accent)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            group.options.forEachIndexed { index, option ->
                TvToggleChip(option.label, option.isSelected, { onToggle(index) }, if (entry != null && index == 0) Modifier.entersAt(entry) else Modifier)
            }
        }
    }
}

@Composable
fun TvToggleChip(label: String, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    TvPressable(
        onClick,
        ArclightRadius.pill,
        modifier.height(31.dp).semantics { selected = isSelected },
        container = colors.raised,
    ) { isFocused ->
        val outline = if (isSelected && !isFocused) Modifier.border(1.5.dp, colors.accent, CircleShape) else Modifier
        Box(outline.fillMaxHeight().padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(label, style = TvText.cardTitle.copy(fontSize = 13.sp), color = if (isFocused) colors.onAccent else if (isSelected) colors.accent else colors.text, maxLines = 1)
        }
    }
}
