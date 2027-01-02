package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.android.ext.android.get
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.BestMatch
import studio.gooofy.arclight.features.library.presentation.GenreTile
import studio.gooofy.arclight.features.library.presentation.PersonHit
import studio.gooofy.arclight.features.library.presentation.SearchAction
import studio.gooofy.arclight.features.library.presentation.SearchHit
import studio.gooofy.arclight.features.library.presentation.SearchState
import studio.gooofy.arclight.features.library.presentation.SearchViewModel
import studio.gooofy.arclight.features.library.presentation.badges
import studio.gooofy.arclight.features.library.presentation.searchDetail
import studio.gooofy.arclight.ui.GenreCard
import studio.gooofy.arclight.ui.components.LoadingDial
import studio.gooofy.arclight.ui.components.fadesTopEdge
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val TypingWidth = 345.dp
private val ResultsStart = 457.dp
private val BestMatchWidth = 260.dp
private val PosterWidth = 101.5.dp
private val StillWidth = 180.dp
private const val GENRE_COLUMNS = 2
private const val BEST_KEY = "best"

@Composable
fun TvSearchScreen(viewModel: SearchViewModel, onOpen: (MediaItem) -> Unit, onOpenPerson: (PersonHit) -> Unit, onBrowse: (GenreTile) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = rememberTvFocus()
    val keyboard = rememberEntry()
    val open = { item: MediaItem ->
        viewModel.onAction(SearchAction.OpenResult)
        onOpen(item)
    }
    val openPerson = { hit: PersonHit ->
        viewModel.onAction(SearchAction.OpenResult)
        onOpenPerson(hit)
    }
    TvPage(focus.entry, fallback = keyboard) {
        Box(Modifier.padding(start = ResultsStart - TvSpace.ring).fillMaxSize()) {
            if (state.hasQuery) Results(state, focus, open, openPerson) else Genres(state.genres, focus, onBrowse)
        }
        Typing(state, viewModel::onAction, keyboard, Modifier.padding(start = TvSpace.content, top = TvSpace.top).width(TypingWidth).forgets(focus))
    }
}

@Composable
private fun Typing(state: SearchState, onAction: (SearchAction) -> Unit, keyboard: FocusRequester, modifier: Modifier) {
    val colors = ArclightTheme.colors
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().height(42.dp).background(colors.surface, CircleShape).border(1.dp, colors.line, CircleShape).padding(horizontal = 20.dp),
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            Icon(ArclightIcons.Search, contentDescription = null, Modifier.size(17.dp))
            TvFieldText(state.query, "Tune to a title", isActive = true)
        }
        TvKeyboard(state.query, { onAction(SearchAction.ChangeQuery(it)) }, TvKeyboardKind.Search, TypingWidth, 41.dp, keyboard, Modifier.padding(top = 17.dp))
        if (state.recentTerms.isNotEmpty()) Recent(state.recentTerms) { onAction(SearchAction.UseRecent(it)) }
    }
}

@Composable
private fun Recent(terms: List<String>, onUse: (String) -> Unit) {
    Column(Modifier.padding(top = 30.dp), Arrangement.spacedBy(7.dp)) {
        Text("RECENT", style = TvText.label, color = ArclightTheme.colors.accent)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp), maxLines = 2) {
            terms.forEach { TvToggleChip(it, isSelected = false, { onUse(it) }, Modifier.widthIn(max = TypingWidth / 2)) }
        }
    }
}

@Composable
private fun BoxScope.Results(state: SearchState, focus: TvFocusMemory, onOpen: (MediaItem) -> Unit, onOpenPerson: (PersonHit) -> Unit) {
    val error = state.error
    val center = Modifier.align(Alignment.Center).padding(end = TvSpace.edge)
    when {
        error != null && state.isEmpty -> TvMessage("Can't search right now", error.userMessage, center)
        state.showsNoMatches -> TvMessage("No matches", state.noMatchesMessage, center)
        state.isLoading -> LoadingDial(center)
        else -> Shelves(state, focus, onOpen, onOpenPerson)
    }
}

private sealed interface Shelf {
    data class Best(val match: BestMatch) : Shelf
    data class Titles(val title: String, val hits: List<SearchHit>, val isWide: Boolean = false) : Shelf
    data class People(val hits: List<PersonHit>) : Shelf
}

private val SearchState.shelves: List<Shelf>
    get() = listOfNotNull(
        shownBestMatch?.let(Shelf::Best),
        Shelf.Titles("Movies", movies).takeIf { movies.isNotEmpty() },
        Shelf.Titles("Shows", shows).takeIf { shows.isNotEmpty() },
        Shelf.People(shownPeople).takeIf { shownPeople.isNotEmpty() },
        Shelf.Titles("Episodes", episodes, isWide = true).takeIf { episodes.isNotEmpty() },
    )

@Composable
private fun Shelves(state: SearchState, focus: TvFocusMemory, onOpen: (MediaItem) -> Unit, onOpenPerson: (PersonHit) -> Unit) {
    val shelves = state.shelves
    TvSections(shelves.size, contentPadding = PaddingValues(top = 31.dp, bottom = TvSpace.top), resetKey = state.query) { index, isCurrent ->
        when (val shelf = shelves[index]) {
            is Shelf.Best -> Best(shelf.match, isCurrent, focus, onOpen)
            is Shelf.Titles -> TvRow(shelf.title, isCurrent, inset = TvSpace.ring) {
                items(shelf.hits, key = { it.item.key }) { (item) ->
                    TvCard(
                        item,
                        onOpen,
                        Modifier.remembered(focus, item.key),
                        if (shelf.isWide) StillWidth else PosterWidth,
                        shelf.isWide,
                        caption = if (shelf.isWide) TvCaption(item.title, item.searchDetail) else item.titleCaption,
                    )
                }
            }
            is Shelf.People -> TvRow("People", isCurrent, inset = TvSpace.ring) {
                items(shelf.hits) { hit -> TvPersonCard(hit.person.name, hit.person.imageUrl, { onOpenPerson(hit) }, Modifier.remembered(focus, "person/${hit.person.id.value}")) }
            }
        }
    }
}

@Composable
private fun Best(match: BestMatch, isCurrent: Boolean, focus: TvFocusMemory, onOpen: (MediaItem) -> Unit) {
    val item = match.hit.item
    Column(Modifier.padding(start = TvSpace.ring, end = TvSpace.edge), Arrangement.spacedBy(14.dp)) {
        TvSectionTitle("Best match", isCurrent = isCurrent)
        Row(horizontalArrangement = Arrangement.spacedBy(TvSpace.card)) {
            TvCard(item, onOpen, Modifier.remembered(focus, BEST_KEY), BestMatchWidth, isWide = true)
            Column(Modifier.padding(top = 11.dp), Arrangement.spacedBy(9.dp)) {
                Text(item.title, style = TvText.episode, maxLines = 2, overflow = TextOverflow.Ellipsis)
                match.detail?.let { Text(it, style = TvText.overview, maxLines = 2) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { match.badges.forEach { TvChip(it) } }
            }
        }
    }
}

@Composable
private fun Genres(genres: List<GenreTile>, focus: TvFocusMemory, onBrowse: (GenreTile) -> Unit) {
    if (genres.isEmpty()) return
    Column(Modifier.padding(top = 31.dp), Arrangement.spacedBy(4.dp)) {
        TvSectionTitle("Browse", Modifier.padding(start = TvSpace.ring))
        LazyVerticalGrid(
            GridCells.Fixed(GENRE_COLUMNS),
            Modifier.fadesTopEdge(opaqueFrom = TvSpace.ring),
            contentPadding = PaddingValues(start = TvSpace.ring, top = TvSpace.ring, end = TvSpace.edge, bottom = TvSpace.top),
            horizontalArrangement = Arrangement.spacedBy(TvSpace.card),
            verticalArrangement = Arrangement.spacedBy(TvSpace.card),
        ) {
            items(genres, key = { it.name }) { genre ->
                TvPressable({ onBrowse(genre) }, ArclightRadius.l, Modifier.remembered(focus, "genre/${genre.name}"), focusedContainer = Color.Transparent) { _ ->
                    GenreCard(genre, onClick = null, Modifier.fillMaxWidth())
                }
            }
        }
    }
}
