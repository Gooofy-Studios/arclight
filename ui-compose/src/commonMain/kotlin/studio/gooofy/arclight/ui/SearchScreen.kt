package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.BestMatch
import studio.gooofy.arclight.features.library.presentation.GenreTile
import studio.gooofy.arclight.features.library.presentation.PersonHit
import studio.gooofy.arclight.features.library.presentation.SearchAction
import studio.gooofy.arclight.features.library.presentation.SearchFilter
import studio.gooofy.arclight.features.library.presentation.SearchHit
import studio.gooofy.arclight.features.library.presentation.SearchState
import studio.gooofy.arclight.features.library.presentation.SearchViewModel
import studio.gooofy.arclight.features.library.presentation.searchDetail
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.EmptyState
import studio.gooofy.arclight.ui.components.ErrorCard
import studio.gooofy.arclight.ui.components.FilterChips
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.MediaRow
import studio.gooofy.arclight.ui.components.OnTabReselected
import studio.gooofy.arclight.ui.components.POSTER_RATIO
import studio.gooofy.arclight.ui.components.Pills
import studio.gooofy.arclight.ui.components.SearchField
import studio.gooofy.arclight.ui.components.SectionHeader
import studio.gooofy.arclight.ui.components.SweepingDial
import studio.gooofy.arclight.ui.components.TabletInset
import studio.gooofy.arclight.ui.components.WIDE_RATIO
import studio.gooofy.arclight.ui.components.WindowTier
import studio.gooofy.arclight.ui.components.highlighted
import studio.gooofy.arclight.ui.components.pressable
import studio.gooofy.arclight.ui.components.rememberPressAnchor
import studio.gooofy.arclight.ui.components.shadesStatusBar
import studio.gooofy.arclight.ui.components.withHorizontal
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
    val window = LocalWindowLayout.current
    val edge = if (window.isTablet) TabletInset - ArclightSpace.xl else 0.dp
    val padding = contentPadding.withHorizontal(edge)
    val genreColumns = if (window.isTablet) window.fitColumns(GenreMinWidth, ArclightSpace.m) else 2
    if (window.tier >= WindowTier.Medium) {
        SplitSearch(state, viewModel::onAction, results, padding, genreColumns)
        return
    }
    val listState = rememberLazyListState()
    OnTabReselected { listState.animateScrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize().shadesStatusBar(contentPadding.calculateTopPadding()), listState, contentPadding = padding, userScrollEnabled = !state.showsNoMatches) {
        item { LargeTitle("Search", Modifier.padding(top = ArclightSpace.l)) }
        item { QueryField(state, viewModel::onAction) }
        if (state.hasQuery) {
            results(state, viewModel::onAction, results)
        } else {
            suggestions(state, viewModel::onAction, genreColumns, callbacks.onBrowse)
        }
    }
}

private fun LazyListScope.suggestions(state: SearchState, onAction: (SearchAction) -> Unit, genreColumns: Int, onBrowse: (GenreTile) -> Unit) {
    recentTerms(state.recentTerms, onAction)
    browse(state.genres, genreColumns, onBrowse)
}

@Composable
private fun QueryField(state: SearchState, onAction: (SearchAction) -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        SearchField(
            value = state.query,
            onValueChange = { onAction(SearchAction.ChangeQuery(it)) },
            placeholder = "Tune to a title",
            onSubmit = { onAction(SearchAction.Submit) },
            onCancel = { onAction(SearchAction.Cancel) },
            modifier = Modifier.widthIn(max = TabletSearchWidth).padding(start = ArclightSpace.l, end = ArclightSpace.l, top = ArclightSpace.xl),
        )
    }
}

@Composable
private fun ResultFilters(state: SearchState, onAction: (SearchAction) -> Unit) {
    FilterChips(
        filters,
        state.filter,
        { onAction(SearchAction.ChangeFilter(it)) },
        Modifier.padding(start = ArclightSpace.l, end = ArclightSpace.l, top = ArclightSpace.m),
    )
}

@Composable
private fun SplitSearch(state: SearchState, onAction: (SearchAction) -> Unit, callbacks: SearchCallbacks, padding: PaddingValues, genreColumns: Int) {
    val bottom = Modifier.padding(bottom = padding.calculateBottomPadding())
    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding(), start = padding.calculateLeftPadding(LayoutDirection.Ltr), end = padding.calculateRightPadding(LayoutDirection.Ltr))) {
        LargeTitle("Search", Modifier.padding(top = ArclightSpace.l))
        QueryField(state, onAction)
        if (state.hasQuery) ResultFilters(state, onAction)
        val best = state.shownBestMatch
        when {
            !state.hasQuery -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = padding.calculateBottomPadding())) {
                suggestions(state, onAction, genreColumns, callbacks.onBrowse)
            }
            state.hasResultMessage -> ResultMessage(state)
            best == null -> Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) { Box(bottom) { ResultGroups(state, callbacks) } }
            else -> Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xxl)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    SectionHeader("Best match", Modifier.padding(top = ArclightSpace.xxl, bottom = ArclightSpace.xs))
                    BestMatchCard(best, callbacks, Modifier.padding(horizontal = ArclightSpace.l), isLarge = true)
                }
                Box(Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState())) { Box(bottom) { ResultGroups(state, callbacks) } }
            }
        }
    }
}

private val SearchState.hasResultMessage get() = error != null || showsNoMatches || isLoading

@Composable
private fun ResultMessage(state: SearchState) {
    val error = state.error
    when {
        error != null -> ErrorCard(error.userMessage, Modifier.padding(horizontal = ArclightSpace.xl, vertical = ArclightSpace.xxl))
        state.showsNoMatches -> EmptyState("No matches", state.noMatchesMessage, Modifier.padding(top = 72.dp))
        state.isLoading -> Searching()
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

private fun LazyListScope.browse(genres: List<GenreTile>, columns: Int, onBrowse: (GenreTile) -> Unit) {
    if (genres.isEmpty()) return
    item { SectionHeader("Browse", Modifier.padding(top = ArclightSpace.xxl, bottom = ArclightSpace.xs)) }
    items(genres.chunked(columns), key = { row -> row.joinToString { it.name } }) { row ->
        Row(
            Modifier.padding(horizontal = ArclightSpace.l, vertical = ArclightSpace.m / 2),
            horizontalArrangement = Arrangement.spacedBy(ArclightSpace.m),
        ) {
            row.forEach { genre -> GenreCard(genre, { onBrowse(genre) }, Modifier.weight(1f)) }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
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
    item { ResultFilters(state, onAction) }
    if (state.hasResultMessage) {
        item { ResultMessage(state) }
        return
    }
    state.shownBestMatch?.let {
        item(key = "best") {
            BestMatchCard(it, callbacks, Modifier.padding(start = ArclightSpace.l, end = ArclightSpace.l, top = ArclightSpace.l))
        }
    }
    item(key = "groups") { ResultGroups(state, callbacks) }
}

@Composable
private fun ResultGroups(state: SearchState, callbacks: SearchCallbacks) {
    Column {
        ResultGroup("Movies", state.movies, ResultArt.Poster, callbacks.onOpenItem)
        ResultGroup("Shows", state.shows, ResultArt.Poster, callbacks.onOpenItem)
        PeopleGroup(state.shownPeople, callbacks.onOpenPerson)
        ResultGroup("Episodes", state.episodes, ResultArt.Still, callbacks.onOpenItem)
    }
}

@Composable
private fun BestMatchCard(match: BestMatch, callbacks: SearchCallbacks, modifier: Modifier, isLarge: Boolean = false) {
    val colors = ArclightTheme.colors
    val item = match.hit.item
    val shape = RoundedCornerShape(ArclightRadius.xl)
    val anchor = rememberPressAnchor()
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.line, shape)
            .pressable(anchor, { callbacks.onOpenItem(item) }, onLongClick = null)
            .padding(ArclightSpace.m),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.l),
    ) {
        Artwork(item.posterUrl, item.title, Modifier.width(if (isLarge) TabletBestMatchPosterWidth else BestMatchPosterWidth).aspectRatio(POSTER_RATIO), radius = ArclightRadius.m, anchor = anchor)
        Column(Modifier.weight(1f).padding(top = 6.dp)) {
            Text(highlighted(item.title, match.hit.match), style = if (isLarge) ArclightTheme.typography.title else ArclightTheme.typography.section, maxLines = 2, overflow = TextOverflow.Ellipsis)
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

@Composable
private fun ResultGroup(title: String, hits: List<SearchHit>, art: ResultArt, onOpen: (MediaItem) -> Unit) {
    if (hits.isEmpty()) return
    SectionHeader(title, Modifier.padding(top = ArclightSpace.xxl, bottom = ArclightSpace.xs))
    hits.forEach { hit ->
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

@Composable
private fun PeopleGroup(hits: List<PersonHit>, onOpen: (PersonHit) -> Unit) {
    if (hits.isEmpty()) return
    SectionHeader("People", Modifier.padding(top = ArclightSpace.xxl, bottom = ArclightSpace.xs))
    hits.forEach { hit ->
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
private val BestMatchPosterWidth = 104.dp
private val TabletBestMatchPosterWidth = 150.dp
private val TabletSearchWidth = 700.dp
private val GenreMinWidth = 220.dp
private const val SEARCH_DIAL_TICKS = 18
private val SearchDialWidth = 170.dp

@Composable
private fun Searching() {
    Box(Modifier.fillMaxWidth().padding(top = 72.dp), contentAlignment = Alignment.Center) {
        SweepingDial(SEARCH_DIAL_TICKS, Modifier.width(SearchDialWidth))
    }
}

@Composable
private fun Message(text: String) {
    Text(text, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted, modifier = Modifier.padding(horizontal = ArclightSpace.xl, vertical = ArclightSpace.xxl))
}
