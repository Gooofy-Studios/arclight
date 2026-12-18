package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import studio.gooofy.arclight.features.library.presentation.BestMatch
import studio.gooofy.arclight.features.library.presentation.GenreTile
import studio.gooofy.arclight.features.library.presentation.PersonHit
import studio.gooofy.arclight.features.library.presentation.SearchHit
import studio.gooofy.arclight.features.library.presentation.searchDetail
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.EmptyState
import studio.gooofy.arclight.ui.components.Pills
import studio.gooofy.arclight.ui.components.highlighted
import studio.gooofy.arclight.ui.components.FilterChips
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.MediaRow
import studio.gooofy.arclight.ui.components.SearchField
import studio.gooofy.arclight.ui.components.POSTER_RATIO
import studio.gooofy.arclight.ui.components.SectionHeader
import studio.gooofy.arclight.ui.components.WIDE_RATIO
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val filters = SearchFilter.entries.map { it to it.label }

class SearchCallbacks(
    val onOpenItem: (MediaItem) -> Unit,
    val onPlay: (MediaItem) -> Unit,
    val onOpenPerson: (PersonHit) -> Unit,
    val onBrowse: (GenreTile) -> Unit,
)

@Composable
fun SearchScreen(viewModel: SearchViewModel, callbacks: SearchCallbacks, contentPadding: PaddingValues) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val opened: (() -> Unit) -> Unit = { open ->
        viewModel.onAction(SearchAction.OpenResult)
        open()
    }
    val results = SearchCallbacks(
        onOpenItem = { opened { callbacks.onOpenItem(it) } },
        onPlay = { opened { callbacks.onPlay(it) } },
        onOpenPerson = { opened { callbacks.onOpenPerson(it) } },
        onBrowse = callbacks.onBrowse,
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { LargeTitle("Search", Modifier.padding(top = ArclightSpace.l)) }
        item {
            SearchField(
                value = state.query,
                onValueChange = { viewModel.onAction(SearchAction.ChangeQuery(it)) },
                placeholder = "Movies, shows, people",
                onSubmit = { viewModel.onAction(SearchAction.Submit) },
                onCancel = { viewModel.onAction(SearchAction.Cancel) },
                modifier = Modifier.padding(start = ArclightSpace.l, end = ArclightSpace.l, top = ArclightSpace.xl),
            )
        }
        if (state.hasQuery) {
            results(state, viewModel::onAction, results)
        } else {
            recentTerms(state.recentTerms, viewModel::onAction)
            browse(state.genres, callbacks.onBrowse)
        }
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

private fun LazyListScope.browse(genres: List<GenreTile>, onBrowse: (GenreTile) -> Unit) {
    if (genres.isEmpty()) return
    item { SectionHeader("Browse", Modifier.padding(top = ArclightSpace.xxl, bottom = ArclightSpace.xs)) }
    items(genres.chunked(2), key = { row -> row.joinToString { it.name } }) { row ->
        Row(
            Modifier.padding(horizontal = ArclightSpace.l, vertical = ArclightSpace.m / 2),
            horizontalArrangement = Arrangement.spacedBy(ArclightSpace.m),
        ) {
            row.forEach { genre -> GenreCard(genre, { onBrowse(genre) }, Modifier.weight(1f)) }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun GenreCard(genre: GenreTile, onClick: () -> Unit, modifier: Modifier) {
    Artwork(genre.imageUrl, genre.name, modifier.aspectRatio(GENRE_RATIO), radius = ArclightRadius.l, onClick = onClick) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))))
        Text(
            genre.name,
            style = ArclightTheme.typography.title,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(ArclightSpace.l),
        )
    }
}

private fun LazyListScope.results(state: SearchState, onAction: (SearchAction) -> Unit, callbacks: SearchCallbacks) {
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
        state.isLoading -> item { Searching() }
        else -> {
            state.shownBestMatch?.let { best ->
                item(key = "best") {
                    BestMatchCard(best, callbacks, Modifier.padding(start = ArclightSpace.l, end = ArclightSpace.l, top = ArclightSpace.l))
                }
            }
            resultGroup("Movies", state.movies, ResultArt.Poster, callbacks.onOpenItem)
            resultGroup("Shows", state.shows, ResultArt.Poster, callbacks.onOpenItem)
            peopleGroup(state.shownPeople, callbacks.onOpenPerson)
            resultGroup("Episodes", state.episodes, ResultArt.Still, callbacks.onOpenItem)
        }
    }
}

@Composable
private fun BestMatchCard(match: BestMatch, callbacks: SearchCallbacks, modifier: Modifier) {
    val colors = ArclightTheme.colors
    val item = match.hit.item
    val shape = RoundedCornerShape(ArclightRadius.xl)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.line, shape)
            .clickable { callbacks.onOpenItem(item) }
            .padding(ArclightSpace.m),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.l),
    ) {
        Artwork(item.posterUrl, item.title, Modifier.width(104.dp).aspectRatio(POSTER_RATIO), radius = ArclightRadius.m)
        Column(Modifier.weight(1f).padding(top = 6.dp)) {
            Text(highlighted(item.title, match.hit.match), style = ArclightTheme.typography.section, maxLines = 2, overflow = TextOverflow.Ellipsis)
            match.detail?.let { Text(it, style = ArclightTheme.typography.secondary, color = colors.muted, modifier = Modifier.padding(top = 6.dp)) }
            if (match.badges.isNotEmpty()) Pills(match.badges, Modifier.padding(top = ArclightSpace.s))
            match.playTarget?.let { target ->
                Row(
                    Modifier
                        .padding(top = ArclightSpace.m)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable(role = Role.Button) { callbacks.onPlay(target) }
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(ArclightIcons.Play, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(14.dp))
                    Text("Play", style = ArclightTheme.typography.button, color = colors.onAccent)
                }
            }
        }
    }
}

private enum class ResultArt(val ratio: Float, val width: Dp, val url: (MediaItem) -> String?) {
    Poster(POSTER_RATIO, 56.dp, { it.posterUrl }),
    Still(WIDE_RATIO, 120.dp, { it.thumbUrl ?: it.posterUrl }),
}

private fun LazyListScope.resultGroup(title: String, hits: List<SearchHit>, art: ResultArt, onOpen: (MediaItem) -> Unit) {
    if (hits.isEmpty()) return
    item(key = title) { SectionHeader(title, Modifier.padding(top = ArclightSpace.xxl, bottom = ArclightSpace.xs)) }
    items(hits, key = { "$title/${it.item.sourceId.value}/${it.item.id.value}" }) { hit ->
        MediaRow(
            title = hit.item.title,
            subtitle = hit.item.searchDetail,
            imageUrl = art.url(hit.item),
            imageWidth = art.width,
            imageRatio = art.ratio,
            onClick = { onOpen(hit.item) },
            modifier = Modifier.padding(horizontal = ArclightSpace.l, vertical = 7.dp),
            titleMatch = hit.match,
        )
    }
}

private fun LazyListScope.peopleGroup(hits: List<PersonHit>, onOpen: (PersonHit) -> Unit) {
    if (hits.isEmpty()) return
    item(key = "People") { SectionHeader("People", Modifier.padding(top = ArclightSpace.xxl, bottom = ArclightSpace.xs)) }
    items(hits, key = { "People/${it.sourceId.value}/${it.person.id.value}" }) { hit ->
        MediaRow(
            title = hit.person.name,
            subtitle = null,
            imageUrl = hit.person.imageUrl,
            imageWidth = 56.dp,
            imageRatio = 1f,
            onClick = { onOpen(hit) },
            modifier = Modifier.padding(horizontal = ArclightSpace.l, vertical = 7.dp),
            titleMatch = hit.match,
            imageRadius = 28.dp,
        )
    }
}

private const val GENRE_RATIO = 2.05f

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
