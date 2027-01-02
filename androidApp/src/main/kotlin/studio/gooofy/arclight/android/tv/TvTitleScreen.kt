package studio.gooofy.arclight.android.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import org.koin.android.ext.android.get
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.features.library.presentation.DetailAction
import studio.gooofy.arclight.features.library.presentation.DetailMoreEntry
import studio.gooofy.arclight.features.library.presentation.DetailState
import studio.gooofy.arclight.features.library.presentation.DetailViewModel
import studio.gooofy.arclight.features.library.presentation.ItemMenuEntry
import studio.gooofy.arclight.features.library.presentation.badges
import studio.gooofy.arclight.features.library.presentation.detailFacts
import studio.gooofy.arclight.features.library.presentation.episodeLabel
import studio.gooofy.arclight.features.library.presentation.episodeStripStart
import studio.gooofy.arclight.features.library.presentation.extraLabel
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.isWatched
import studio.gooofy.arclight.features.library.presentation.landscapeArtUrl
import studio.gooofy.arclight.features.library.presentation.numberedTitle
import studio.gooofy.arclight.features.library.presentation.playLabel
import studio.gooofy.arclight.features.library.presentation.seasonExtrasTitle
import studio.gooofy.arclight.ui.Ratings
import studio.gooofy.arclight.ui.icon
import studio.gooofy.arclight.ui.theme.ArclightIcons

private val LogoHeight = 75.dp
private val ShowLogoHeight = 56.dp
private val InfoWidth = 440.dp
private val TitleTop = 40.dp
private val EpisodeWidth = 270.dp
private val ExtraWidth = 200.dp
private val PosterWidth = 106.dp
private const val DIMMED_BACKDROP_ALPHA = 0.2f
private const val PLAY_KEY = "play"

private enum class TitleRow { Episodes, SeasonExtras, Cast, Extras, Similar }

@Composable
fun TvTitleScreen(
    viewModel: DetailViewModel,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpen: (MediaItem) -> Unit,
    onOpenPerson: (Person) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = rememberTvFocus()
    val fallback = rememberEntry()
    val item = state.item
    val error = state.error
    TvPage(focus.entry, fallback = fallback) {
        when {
            item != null -> TitlePage(item, state, focus, fallback, viewModel::onAction, onPlay, onOpen, onOpenPerson)
            error != null -> TvMessage("Can't open this title", error.userMessage, Modifier.align(Alignment.Center), "Try again", fallback) { viewModel.onAction(DetailAction.Refresh) }
            else -> TvLoading(fallback, Modifier.align(Alignment.Center))
        }
    }
    EntersWhenReady(focus, fallback, hasFallback = item != null || error != null, isReady = state.isReady)
}

private val DetailState.isReady: Boolean
    get() = if (item?.type == MediaItemType.Series) episodes.any { it.id == playTarget?.id } else playTarget != null

@Composable
private fun TitlePage(
    item: MediaItem,
    state: DetailState,
    focus: TvFocusMemory,
    fallback: FocusRequester,
    onAction: (DetailAction) -> Unit,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpen: (MediaItem) -> Unit,
    onOpenPerson: (Person) -> Unit,
) {
    val isShow = item.type == MediaItemType.Series
    val rows = state.rows
    var focusedEpisode by remember { mutableStateOf<String?>(null) }
    var isOnHeader by remember { mutableStateOf(true) }
    val backdropAlpha by animateFloatAsState(if (isOnHeader) 1f else DIMMED_BACKDROP_ALPHA)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = backdropAlpha }) {
        if (isShow) TvBackdrop(item, Modifier.align(Alignment.TopEnd)) else TvFullBackdrop(item)
    }
    TvSections(maxOf(1, rows.size), contentPadding = PaddingValues(top = TitleTop, bottom = TvSpace.top)) { index, isCurrent ->
        if (isCurrent) SideEffect { isOnHeader = index == 0 }
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (index == 0) {
                val episode = state.episodes.firstOrNull { it.key == focusedEpisode } ?: state.playTarget
                TitleHeader(item, state, episode.takeIf { isShow }, focus, fallback, onAction, onPlay, onOpen)
            }
            rows.getOrNull(index)?.let { row ->
                TitleRowContent(row, state, isCurrent || index == 0, focus, onAction, onPlay, onOpen, onOpenPerson) { focusedEpisode = it.key }
            }
        }
    }
}

private val DetailState.rows: List<TitleRow>
    get() = listOfNotNull(
        TitleRow.Episodes.takeIf { item?.type == MediaItemType.Series },
        TitleRow.SeasonExtras.takeIf { seasonExtras.isNotEmpty() },
        TitleRow.Cast.takeIf { item?.details?.cast?.isNotEmpty() == true },
        TitleRow.Extras.takeIf { extrasRow.isNotEmpty() },
        TitleRow.Similar.takeIf { similar.isNotEmpty() },
    )

@Composable
private fun TitleHeader(
    item: MediaItem,
    state: DetailState,
    episode: MediaItem?,
    focus: TvFocusMemory,
    fallback: FocusRequester,
    onAction: (DetailAction) -> Unit,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpen: (MediaItem) -> Unit,
) {
    val isShow = item.type == MediaItemType.Series
    Column(Modifier.padding(horizontal = TvSpace.edge), Arrangement.spacedBy(12.dp)) {
        TvTitleLogo(item, if (isShow) ShowLogoHeight else LogoHeight)
        item.episodeLabel?.takeIf { item.type == MediaItemType.Episode }?.let { Text(it, style = TvText.episode, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            item.detailFacts.forEach { Text(it, style = TvText.overview, maxLines = 1) }
            Ratings(state)
        }
        if (state.badges.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { state.badges.forEach { TvChip(it) } }
        if (isShow) EpisodeInfo(item, episode) else item.overview?.let { Overview(it, maxLines = 3) }
        TitleActions(item, state, focus, fallback, onPlay, onOpen)
        state.tracks?.takeUnless { isShow }?.let { TrackCards(it, state, focus, onAction) }
    }
}

@Composable
private fun EpisodeInfo(show: MediaItem, episode: MediaItem?) {
    Text(episode?.numberedTitle.orEmpty(), Modifier.width(InfoWidth), style = TvText.episode, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Overview(episode?.overview ?: show.overview.orEmpty(), maxLines = 2, minLines = 2)
}

@Composable
private fun Overview(text: String, maxLines: Int, minLines: Int = 1) {
    Text(text, Modifier.width(InfoWidth), style = TvText.overview, maxLines = maxLines, minLines = minLines, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun TitleActions(
    item: MediaItem,
    state: DetailState,
    focus: TvFocusMemory,
    fallback: FocusRequester,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpen: (MediaItem) -> Unit,
) {
    val menu = LocalTvItemMenu.current
    val target = state.playTarget
    val label = state.playLabel
    val trailer = state.trailer
    var showsMore by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        if (target != null && label != null) {
            TvButton(
                label.title,
                { onPlay(target, state.start()) },
                Modifier.remembered(focus, PLAY_KEY, isDefault = item.type != MediaItemType.Series),
                icon = ArclightIcons.Play,
                detail = label.detail,
            )
        }
        if (target != null && state.canRestart) TvCircleButton(ArclightIcons.Restart, "Restart", { onPlay(target, state.start(fromBeginning = true)) }, Modifier.forgets(focus))
        trailer?.let { TvCircleButton(ArclightIcons.Film, "Trailer", { onPlay(it, state.extraStart) }, Modifier.forgets(focus)) }
        TvCircleButton(
            ArclightIcons.Check,
            if (item.isWatched) "Mark as unwatched" else "Mark as watched",
            { menu.select(item, if (item.isWatched) ItemMenuEntry.MarkUnwatched else ItemMenuEntry.MarkWatched) },
            Modifier.entersAt(fallback).forgets(focus),
            isOn = item.isWatched,
        )
        if (item.canBeFavorite) {
            val isFavorite = item.userData.isFavorite
            TvHeartButton(isFavorite, { menu.select(item, if (isFavorite) ItemMenuEntry.RemoveFromFavorites else ItemMenuEntry.AddToFavorites) }, Modifier.forgets(focus))
        }
        if (state.tvMoreEntries.isNotEmpty()) TvCircleButton(ArclightIcons.More, "More", { showsMore = true }, Modifier.forgets(focus))
    }
    if (showsMore) MorePanel(item, state.tvMoreEntries, onOpen) { showsMore = false }
}

private val DetailState.tvMoreEntries: List<DetailMoreEntry> get() = moreEntries - DetailMoreEntry.ChangeArtwork

@Composable
private fun MorePanel(item: MediaItem, entries: List<DetailMoreEntry>, onOpen: (MediaItem) -> Unit, onClose: () -> Unit) {
    val menu = LocalTvItemMenu.current
    TvChoicePanel(item.headline, entries.map { TvChoice(it.label, icon = it.icon) }, onClose) { index ->
        onClose()
        when (val entry = entries[index]) {
            DetailMoreEntry.AddToCollection -> menu.select(item, ItemMenuEntry.AddToCollection)
            DetailMoreEntry.ChangeArtwork -> Unit
            is DetailMoreEntry.Open -> onOpen(entry.item)
        }
    }
}

@Composable
private fun TitleRowContent(
    row: TitleRow,
    state: DetailState,
    isCurrent: Boolean,
    focus: TvFocusMemory,
    onAction: (DetailAction) -> Unit,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpen: (MediaItem) -> Unit,
    onOpenPerson: (Person) -> Unit,
    onFocusEpisode: (MediaItem) -> Unit,
) {
    val playExtra = { extra: MediaItem -> onPlay(extra, state.extraStart) }
    when (row) {
        TitleRow.Episodes -> Episodes(state, focus, onAction, onOpen, onFocusEpisode)
        TitleRow.SeasonExtras -> Extras(state.seasonExtrasTitle, state.seasonExtras, isCurrent, focus, playExtra)
        TitleRow.Cast -> Cast(state.item?.details?.cast.orEmpty(), isCurrent, focus, onOpenPerson)
        TitleRow.Extras -> Extras("Extras", state.extrasRow, isCurrent, focus, playExtra)
        TitleRow.Similar -> TvRow("More like this", isCurrent) {
            items(state.similar, key = { it.key }) { TvCard(it, onOpen, Modifier.remembered(focus, "similar/${it.key}"), PosterWidth, caption = it.titleCaption) }
        }
    }
}

@Composable
private fun Episodes(state: DetailState, focus: TvFocusMemory, onAction: (DetailAction) -> Unit, onOpen: (MediaItem) -> Unit, onFocus: (MediaItem) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
        if (state.seasons.size > 1) {
            TvPills(
                state.seasons.map { it.id to it.title },
                state.seasonId,
                { onAction(DetailAction.SelectSeason(it)) },
                Modifier.padding(start = TvSpace.edge - TvSpace.ring).forgets(focus),
            )
        }
        val target = state.playTarget?.id
        val error = state.episodesError
        if (error != null) TvButton("Try again", { onAction(DetailAction.Refresh) }, Modifier.padding(start = TvSpace.edge), isPrimary = false, detail = error.userMessage)
        key(state.seasonId, state.episodes.isEmpty()) {
            TvRow(title = null, isCurrent = true, state = rememberLazyListState(episodeStripStart(state.episodes, target))) {
                items(state.episodes, key = { it.key }) { episode ->
                    TvCard(
                        episode,
                        onOpen,
                        Modifier.onFocusChanged { if (it.isFocused) onFocus(episode) }.remembered(focus, "episode/${episode.key}", isDefault = episode.id == target),
                        EpisodeWidth,
                        isWide = true,
                        imageUrl = episode.thumbUrl ?: episode.landscapeArtUrl,
                        caption = episode.episodeCaption,
                    )
                }
            }
        }
    }
}

@Composable
private fun Cast(cast: List<Person>, isCurrent: Boolean, focus: TvFocusMemory, onOpen: (Person) -> Unit) {
    TvRow("Cast", isCurrent, spacing = 22.dp) {
        itemsIndexed(cast) { index, person -> TvPersonCard(person.name, person.imageUrl, { onOpen(person) }, Modifier.remembered(focus, "cast/$index")) }
    }
}

@Composable
private fun Extras(title: String, extras: List<MediaItem>, isCurrent: Boolean, focus: TvFocusMemory, onPlay: (MediaItem) -> Unit) {
    TvRow(title, isCurrent) {
        items(extras, key = { it.key }) { extra ->
            TvCard(
                extra,
                onPlay,
                Modifier.remembered(focus, "extra/${extra.key}"),
                ExtraWidth,
                isWide = true,
                imageUrl = extra.thumbUrl ?: extra.posterUrl,
                caption = TvCaption(extra.title, extra.extraLabel),
                hasMenu = false,
            )
        }
    }
}
