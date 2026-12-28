package studio.gooofy.arclight.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import studio.gooofy.arclight.ui.components.ScrollBar
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.features.library.presentation.DetailAction
import studio.gooofy.arclight.features.library.presentation.DetailState
import studio.gooofy.arclight.features.library.presentation.badges
import studio.gooofy.arclight.features.library.presentation.detailBackdropUrl
import studio.gooofy.arclight.features.library.presentation.episodeStripStart
import studio.gooofy.arclight.features.library.presentation.episodeHeading
import studio.gooofy.arclight.features.library.presentation.seasonExtrasTitle
import studio.gooofy.arclight.ui.components.Backdrop
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.EpisodeCard
import studio.gooofy.arclight.ui.components.ErrorCard
import studio.gooofy.arclight.ui.components.LocalAppearance
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.WindowTier
import studio.gooofy.arclight.ui.components.Pills
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.components.TabletGridSpacing
import studio.gooofy.arclight.ui.components.TabletInset
import studio.gooofy.arclight.ui.theme.ArclightControl
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val SectionSpacing = 30.dp
private val HeroInset = 60.dp
private val InfoWidth = 500.dp
private val HeroTop = ArclightControl.iconButton + ArclightSpace.l
private val TrackCardWidth = 400.dp
private val TabletLogoWidth = 400.dp
private val TabletLogoHeight = 120.dp
private val EpisodeMinWidth = 240.dp
private val BackdropDimDistance = 320.dp
private const val BACKDROP_BOTTOM_ALPHA = 0.2f
private const val SCROLLED_BACKDROP_ALPHA = 0.3f

private fun dimmedAlpha(progress: Float): Float = 1f - (1f - SCROLLED_BACKDROP_ALPHA) * progress.coerceIn(0f, 1f)

@Composable
internal fun TabletDetail(
    state: DetailState,
    showsMediaBadges: Boolean,
    onAction: (DetailAction) -> Unit,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onOpenPerson: (Person) -> Unit,
    onOpenMediaInfo: (MediaItem, VersionId?) -> Unit,
    onOpenRemoteTrailer: (url: String, videoId: String?) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    var sheet by remember { mutableStateOf<DetailSheet?>(null) }
    val item = state.item
    val appearance = LocalAppearance.current
    val scrollState = rememberScrollState()
    var titleBottom by remember(item?.id) { mutableFloatStateOf(Float.MAX_VALUE) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewport = maxHeight
        val top = contentPadding.calculateTopPadding()
        val bottom = contentPadding.calculateBottomPadding()
        val barBottom = with(LocalDensity.current) { (top + ArclightControl.iconButton).toPx() }
        val isCollapsed by remember(barBottom) { derivedStateOf { titleBottom < barBottom } }
        Backdrop(
            item?.detailBackdropUrl(appearance.episodesUseShowArt),
            Modifier.fillMaxSize().graphicsLayer { alpha = dimmedAlpha(scrollState.value / BackdropDimDistance.toPx()) },
            fadesLeading = true,
            bottomAlpha = BACKDROP_BOTTOM_ALPHA,
            blurs = if (item?.type == MediaItemType.Episode) appearance.blursEpisodeBackdrops else appearance.blursBackdrops,
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(scrollState, overscrollEffect = null).padding(top = top, bottom = bottom + ArclightSpace.xxl),
            verticalArrangement = Arrangement.spacedBy(SectionSpacing),
        ) {
            if (item != null) {
                val info: @Composable () -> Unit = {
                    TabletHeroInfo(
                        item,
                        state,
                        onPlay,
                        onOpenRemoteTrailer,
                        onOpenMediaInfo = { state.versionOwner?.let { onOpenMediaInfo(it, state.tracks?.selection?.versionId) } },
                        onOpenSheet = { sheet = it },
                        onTitleMoved = { titleBottom = it },
                    )
                }
                val tracks: @Composable () -> Unit = { TrackCard(state) { sheet = it } }
                if (item.type == MediaItemType.Series) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = viewport - top),
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Box(Modifier.padding(horizontal = HeroInset).padding(top = HeroTop)) { info() }
                        TabletSeasonEpisodes(state, onAction, onOpenItem, Modifier.padding(top = ArclightSpace.xl, bottom = bottom))
                    }
                    tracks()
                } else {
                    Column(Modifier.padding(horizontal = HeroInset).padding(top = HeroTop)) { info() }
                    tracks()
                }
                TabletSections(item, state, showsMediaBadges, onPlay, onOpenItem, onOpenPerson)
            } else {
                state.error?.let { error ->
                    Text(error.userMessage, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted, modifier = Modifier.padding(start = HeroInset, top = 120.dp))
                }
            }
        }
        HeroBar(item?.title.orEmpty(), isCollapsed, top, TabletInset) { CircleButton(ArclightIcons.ArrowBack, "Back", onBack) }
    }
    sheet?.let { DetailSheetHost(it, state, onAction, onOpenItem) { sheet = null } }
}

@Composable
private fun TrackCard(state: DetailState, onOpenSheet: (DetailSheet) -> Unit) {
    val tracks = state.tracks ?: return
    val width = if (LocalWindowLayout.current.tier == WindowTier.Small) Modifier.fillMaxWidth() else Modifier.widthIn(max = TrackCardWidth)
    TrackRows(tracks, state, Modifier.padding(horizontal = HeroInset).then(width), onOpenSheet)
}

@Composable
private fun TabletHeroInfo(
    item: MediaItem,
    state: DetailState,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpenRemoteTrailer: (url: String, videoId: String?) -> Unit,
    onOpenMediaInfo: () -> Unit,
    onOpenSheet: (DetailSheet) -> Unit,
    onTitleMoved: (bottom: Float) -> Unit,
) {
    Column(Modifier.widthIn(max = InfoWidth), verticalArrangement = Arrangement.spacedBy(ArclightSpace.m)) {
        item.episodeHeading?.let { Text(it, style = ArclightTheme.typography.bodyStrong, color = ArclightTheme.colors.accent) }
        val logo = item.logoUrl.takeIf { item.type != MediaItemType.Episode }
        Box(Modifier.onGloballyPositioned { onTitleMoved(it.positionInRoot().y + it.size.height) }) {
            if (logo != null) {
                Logo(logo, item.title, TabletLogoHeight, Modifier, Alignment.CenterStart, maxWidth = TabletLogoWidth)
            } else {
                Text(item.title, style = ArclightTheme.typography.largeTitle)
            }
        }
        Facts(item, state, Alignment.Start)
        if (state.badges.isNotEmpty()) Pills(state.badges)
        item.overview?.takeIf { it.isNotBlank() }?.let { Box(Modifier.padding(top = ArclightSpace.xxs)) { Overview(it) } }
        PlayActions(
            state,
            onPlay,
            onOpenRemoteTrailer,
            onOpenMore = { onOpenSheet(DetailSheet.More) },
            modifier = Modifier.padding(top = ArclightSpace.xs),
            isInline = true,
            onOpenMediaInfo = onOpenMediaInfo,
        )
    }
}

@Composable
private fun TabletSections(
    item: MediaItem,
    state: DetailState,
    showsMediaBadges: Boolean,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onOpenPerson: (Person) -> Unit,
) {
    val cast = item.details.cast
    Column(Modifier.padding(horizontal = TabletInset), verticalArrangement = Arrangement.spacedBy(SectionSpacing)) {
        if (state.seasonExtras.isNotEmpty()) ExtrasRow(state.seasonExtras, state.seasonExtrasTitle) { onPlay(it, state.extraStart) }
        if (cast.isNotEmpty()) CastRow(cast, onOpenPerson)
        if (state.extrasRow.isNotEmpty()) ExtrasRow(state.extrasRow) { onPlay(it, state.extraStart) }
        if (state.similar.isNotEmpty()) PosterRow("More like this", state.similar, showsMediaBadges, onOpenItem)
    }
}

@Composable
private fun TabletSeasonEpisodes(state: DetailState, onAction: (DetailAction) -> Unit, onOpenItem: (MediaItem) -> Unit, modifier: Modifier) {
    val perPage = LocalWindowLayout.current.fitColumns(EpisodeMinWidth, TabletGridSpacing)
    val startIndex = episodeStripStart(state.episodes, state.playTarget?.id)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
        if (state.seasons.size > 1) SeasonPicker(state, onAction)
        state.episodesError?.let { ErrorCard(it.userMessage, onRetry = { onAction(DetailAction.Refresh) }) }
        key(state.seasonId, startIndex) {
            EpisodeStrip(state.episodes, perPage, startIndex, state.playTarget?.id, onOpenItem)
        }
    }
}

@Composable
private fun EpisodeStrip(episodes: List<MediaItem>, perPage: Int, startIndex: Int, currentId: ItemId?, onOpenItem: (MediaItem) -> Unit) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    val density = LocalDensity.current
    BoxWithConstraints {
        val visibleWidth = maxWidth - TabletInset * 2
        val episodeWidth = (visibleWidth - TabletGridSpacing * (perPage - 1)) / perPage
        val stride = episodeWidth + TabletGridSpacing
        Column(verticalArrangement = Arrangement.spacedBy(TabletGridSpacing), horizontalAlignment = Alignment.CenterHorizontally) {
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = TabletInset),
                horizontalArrangement = Arrangement.spacedBy(TabletGridSpacing),
                verticalAlignment = Alignment.Top,
            ) {
                items(episodes, key = { it.id.value }) { episode ->
                    EpisodeCard(
                        episode,
                        onClick = { onOpenItem(episode) },
                        modifier = Modifier.width(episodeWidth),
                        isCurrent = episode.id == currentId,
                        onLongClick = itemMenuOpener(episode),
                    )
                }
            }
            val scrolled = stride * listState.firstVisibleItemIndex + with(density) { listState.firstVisibleItemScrollOffset.toDp() }
            ScrollBar(scrolled, stride * episodes.size - TabletGridSpacing, visibleWidth)
        }
    }
}

@Composable
private fun SeasonPicker(state: DetailState, onAction: (DetailAction) -> Unit) {
    val scrollState = rememberScrollState()
    val selectedIndex = state.seasons.indexOfFirst { it.id == state.seasonId }.coerceAtLeast(0)
    LaunchedEffect(selectedIndex, scrollState.maxValue) {
        scrollState.animateScrollTo(scrollState.maxValue * selectedIndex / (state.seasons.size - 1).coerceAtLeast(1))
    }
    SegmentedControl(
        state.seasons.map { it.id to it.title },
        state.seasonId,
        { id -> id?.let { onAction(DetailAction.SelectSeason(it)) } },
        modifier = Modifier.horizontalScroll(scrollState).padding(horizontal = TabletInset),
        fillsWidth = false,
    )
}
