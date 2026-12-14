package studio.gooofy.arclight.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.SearchAction
import studio.gooofy.arclight.features.library.presentation.SearchFilter
import studio.gooofy.arclight.features.library.presentation.SearchState
import studio.gooofy.arclight.features.library.presentation.SearchViewModel
import studio.gooofy.arclight.features.library.presentation.searchLabel
import studio.gooofy.arclight.ui.components.EmptyState
import studio.gooofy.arclight.ui.components.FilterChips
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.MediaRow
import studio.gooofy.arclight.ui.components.SearchField
import studio.gooofy.arclight.ui.components.POSTER_RATIO
import studio.gooofy.arclight.ui.components.SectionHeader
import studio.gooofy.arclight.ui.components.WIDE_RATIO
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val filters = SearchFilter.entries.map { it to it.label }

@Composable
fun SearchScreen(viewModel: SearchViewModel, onOpenItem: (MediaItem) -> Unit, contentPadding: PaddingValues) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val open: (MediaItem) -> Unit = {
        viewModel.onAction(SearchAction.OpenResult)
        onOpenItem(it)
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { LargeTitle("Search", Modifier.padding(top = ArclightSpace.l)) }
        item {
            SearchField(
                value = state.query,
                onValueChange = { viewModel.onAction(SearchAction.ChangeQuery(it)) },
                placeholder = "Movies, shows, episodes",
                onSubmit = { viewModel.onAction(SearchAction.Submit) },
                onCancel = { viewModel.onAction(SearchAction.Cancel) },
                modifier = Modifier.padding(start = ArclightSpace.l, end = ArclightSpace.l, top = ArclightSpace.xl),
            )
        }
        if (state.hasQuery) results(state, viewModel::onAction, open) else recentTerms(state.recentTerms, viewModel::onAction)
    }
}

private fun LazyListScope.recentTerms(terms: List<String>, onAction: (SearchAction) -> Unit) {
    if (terms.isEmpty()) return
    item {
        SectionHeader("Recent", Modifier.padding(top = ArclightSpace.xxl, bottom = ArclightSpace.xs)) {
            Text(
                "Clear",
                style = ArclightTheme.typography.bodyStrong,
                color = ArclightTheme.colors.accent,
                modifier = Modifier.clickable(role = Role.Button) { onAction(SearchAction.ClearRecent) },
            )
        }
    }
    items(terms, key = { it }) { term -> RecentTerm(term, onAction) }
}

@Composable
private fun RecentTerm(term: String, onAction: (SearchAction) -> Unit) {
    val colors = ArclightTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onAction(SearchAction.UseRecent(term)) }
            .padding(horizontal = ArclightSpace.xl, vertical = ArclightSpace.s),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ArclightIcons.Clock, contentDescription = null, tint = colors.muted, modifier = Modifier.size(20.dp))
        Text(term, style = ArclightTheme.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Icon(
            ArclightIcons.X,
            contentDescription = "Remove $term",
            tint = colors.muted,
            modifier = Modifier.size(20.dp).clickable(role = Role.Button) { onAction(SearchAction.RemoveRecent(term)) },
        )
    }
}

private fun LazyListScope.results(state: SearchState, onAction: (SearchAction) -> Unit, onOpen: (MediaItem) -> Unit) {
    item {
        FilterChips(
            filters,
            state.filter,
            { onAction(SearchAction.ChangeFilter(it)) },
            Modifier.padding(start = ArclightSpace.l, end = ArclightSpace.l, top = ArclightSpace.m),
        )
    }
    val error = state.error
    when {
        error != null -> item { Message(error.userMessage) }
        state.showsNoMatches -> item {
            EmptyState(ArclightIcons.Search, "No matches", state.noMatchesMessage, Modifier.padding(top = 72.dp))
        }
        state.searchedQuery == null -> item { Searching() }
        else -> {
            resultGroup("Movies", state.movies, ResultArt.Poster, onOpen)
            resultGroup("Shows", state.shows, ResultArt.Poster, onOpen)
            resultGroup("Episodes", state.episodes, ResultArt.Still, onOpen)
        }
    }
}

private enum class ResultArt(val ratio: Float, val width: Dp, val url: (MediaItem) -> String?) {
    Poster(POSTER_RATIO, 64.dp, { it.posterUrl }),
    Still(WIDE_RATIO, 136.dp, { it.thumbUrl ?: it.posterUrl }),
}

private fun LazyListScope.resultGroup(title: String, items: List<MediaItem>, art: ResultArt, onOpen: (MediaItem) -> Unit) {
    if (items.isEmpty()) return
    item(key = title) { SectionHeader(title, Modifier.padding(top = ArclightSpace.xxl, bottom = ArclightSpace.xs)) }
    items(items, key = { "$title/${it.sourceId.value}/${it.id.value}" }) { item ->
        MediaRow(
            title = item.title,
            subtitle = item.searchLabel,
            imageUrl = art.url(item),
            imageWidth = art.width,
            imageRatio = art.ratio,
            onClick = { onOpen(item) },
            modifier = Modifier.padding(horizontal = ArclightSpace.l, vertical = 7.dp),
            titleColor = ArclightTheme.colors.accent,
        )
    }
}

@Composable
private fun Searching() {
    Box(Modifier.fillMaxWidth().padding(top = 72.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(28.dp), color = ArclightTheme.colors.accent, strokeWidth = 2.dp)
    }
}

@Composable
private fun Message(text: String) {
    Text(text, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted, modifier = Modifier.padding(horizontal = ArclightSpace.xl, vertical = ArclightSpace.xxl))
}
