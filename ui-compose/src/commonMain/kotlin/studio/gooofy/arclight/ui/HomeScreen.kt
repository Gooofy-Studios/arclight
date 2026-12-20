package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalDensity
import studio.gooofy.arclight.ui.components.ScrollBar
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.HomeSection
import studio.gooofy.arclight.features.library.presentation.HomeSeeAll
import studio.gooofy.arclight.features.library.presentation.episodeLabel
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.progressFraction
import studio.gooofy.arclight.features.library.presentation.resumeLabel
import studio.gooofy.arclight.features.library.presentation.timeLeftLabel
import studio.gooofy.arclight.features.profiles.presentation.ProfileTile
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.AvatarRing
import studio.gooofy.arclight.ui.components.Filament
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.PagedRow
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.components.SectionHeader
import studio.gooofy.arclight.ui.components.SeeAllLink
import studio.gooofy.arclight.ui.components.Toast
import studio.gooofy.arclight.ui.components.POSTER_RATIO
import studio.gooofy.arclight.ui.components.RingPlayButton
import studio.gooofy.arclight.ui.components.WIDE_RATIO
import studio.gooofy.arclight.ui.components.Wordmark
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val HERO_SPAN = 2
private val ResumeSpacing = 14.dp
private const val RESUME_COLUMNS = 2
private val ResumeMinWidth = 220.dp
private val PosterMinWidth = 120.dp
private val ArtShade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    greeting: String,
    showsMediaBadges: Boolean,
    onOpenItem: (MediaItem) -> Unit,
    onPlayItem: (MediaItem) -> Unit,
    contentPadding: PaddingValues,
    showsWordmark: Boolean,
    profile: ProfileTile?,
    onProfiles: () -> Unit,
    onEditHome: () -> Unit,
    onSeeAll: (HomeSeeAll) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
            if (showsWordmark || profile != null) item { HomeHeader(showsWordmark, profile, onProfiles) }
            item { Greeting(greeting, state.servers.size) }
            items(state.sections) { section ->
                when (section) {
                    is HomeSection.ContinueWatching -> ContinueWatching(section.items, section.row, onPlayItem)
                    is HomeSection.Items -> ItemsRow(section, showsMediaBadges, onOpenItem, onSeeAll)
                }
            }
            item { EditHomeButton(onEditHome) }
        }
        state.unreachableNotice?.let { notice ->
            Toast(
                ArclightIcons.WifiOff,
                notice,
                Modifier.align(Alignment.BottomCenter).padding(contentPadding),
                actionLabel = "Retry",
            ) { viewModel.onAction(HomeAction.Refresh) }
        }
    }
}

@Composable
private fun EditHomeButton(onClick: () -> Unit) {
    val inset = LocalWindowLayout.current.cardInset
    ListCard(Modifier.padding(start = inset, end = inset, top = ArclightSpace.xxl, bottom = ArclightSpace.xl)) {
        ListRow("Edit home screen", subtitle = "Reorder, hide or add rows", icon = ArclightIcons.Layout, onClick = onClick)
    }
}

@Composable
private fun HomeHeader(showsWordmark: Boolean, profile: ProfileTile?, onProfiles: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = ArclightSpace.xl, end = ArclightSpace.xl, top = ArclightSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showsWordmark) Wordmark()
        Spacer(Modifier.weight(1f))
        profile?.let {
            AvatarRing { ProfileFace(it.initial, it.avatar, Modifier.clip(CircleShape).clickable(onClickLabel = "Switch profile", onClick = onProfiles), size = 38.dp) }
        }
    }
}

@Composable
private fun Greeting(greeting: String, serverCount: Int) {
    val inset = LocalWindowLayout.current.inset
    Column(Modifier.padding(start = inset, end = inset, top = ArclightSpace.l)) {
        Text(greeting, style = ArclightTheme.typography.largeTitle)
        if (serverCount > 0) {
            Text(
                if (serverCount == 1) "Your libraries are ready." else "Your libraries from $serverCount servers.",
                style = ArclightTheme.typography.body,
                color = ArclightTheme.colors.muted,
                modifier = Modifier.padding(top = 7.dp),
            )
        }
    }
}

@Composable
private fun ContinueWatching(items: List<MediaItem>, row: HomeRow, onPlayItem: (MediaItem) -> Unit) {
    val window = LocalWindowLayout.current
    val inset = window.cardInset
    val columns = if (window.isTablet) window.fitColumns(ResumeMinWidth, ResumeSpacing) else RESUME_COLUMNS
    val hero = items.first()
    val cards = items.drop(1)
    Box(Modifier.padding(top = ArclightSpace.xxl)) {
        if (window.isTablet) {
            ResumeStrip(hero, cards.chunked(HERO_SPAN), row, inset, columns, onPlayItem)
        } else {
            val rows = if (cards.size > columns) 2 else 1
            val pages = cards.chunked(rows).chunked(columns)
            val pagerState = rememberPagerState { pages.size }
            Column(verticalArrangement = Arrangement.spacedBy(ResumeSpacing), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.padding(horizontal = inset)) {
                    ResumeHero(hero, row, Modifier.fillMaxWidth().aspectRatio(WIDE_RATIO)) { onPlayItem(hero) }
                }
                PagedRow(pagerState, inset, ResumeSpacing) { page ->
                    ResumePage(pages[page], row, columns, onPlayItem)
                }
            }
        }
    }
}

@Composable
private fun ResumeStrip(hero: MediaItem, cardColumns: List<List<MediaItem>>, row: HomeRow, inset: Dp, columns: Int, onPlayItem: (MediaItem) -> Unit) {
    val listState = rememberLazyListState()
    BoxWithConstraints {
        val gridWidth = maxWidth - inset * 2
        val cardWidth = posterRowCardWidth(gridWidth, columns)
        val posterHeight = cardWidth / WIDE_RATIO * HERO_SPAN + ResumeSpacing
        val posterWidth = posterHeight * POSTER_RATIO
        val stripWidth = posterWidth + (cardWidth + ResumeSpacing) * cardColumns.size - ResumeSpacing
        val density = LocalDensity.current
        Column(verticalArrangement = Arrangement.spacedBy(ResumeSpacing), horizontalAlignment = Alignment.CenterHorizontally) {
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = inset),
                horizontalArrangement = Arrangement.spacedBy(ResumeSpacing),
                flingBehavior = rememberSnapFlingBehavior(listState),
            ) {
                item { ResumePosterHero(hero, row, Modifier.size(posterHeight * POSTER_RATIO, posterHeight)) { onPlayItem(hero) } }
                items(cardColumns) { column ->
                    Column(Modifier.width(cardWidth), verticalArrangement = Arrangement.spacedBy(ResumeSpacing)) {
                        column.forEach { item -> ResumeCard(item, row, Modifier.fillMaxWidth()) { onPlayItem(item) } }
                    }
                }
            }
            val scrolled = stripOffset(listState.firstVisibleItemIndex, posterWidth, cardWidth) + with(density) { listState.firstVisibleItemScrollOffset.toDp() }
            ScrollBar(scrolled, stripWidth, gridWidth)
        }
    }
}

private fun stripOffset(index: Int, posterWidth: Dp, cardWidth: Dp): Dp =
    if (index == 0) 0.dp else posterWidth + ResumeSpacing + (cardWidth + ResumeSpacing) * (index - 1)

private fun posterRowCardWidth(gridWidth: Dp, columns: Int): Dp {
    val posterWidthPerCard = POSTER_RATIO * HERO_SPAN / WIDE_RATIO
    return (gridWidth - ResumeSpacing * POSTER_RATIO - ResumeSpacing * columns) / (posterWidthPerCard + columns)
}

@Composable
private fun ResumePage(columns: List<List<MediaItem>>, row: HomeRow, visibleColumns: Int, onPlayItem: (MediaItem) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ResumeSpacing)) {
        repeat(visibleColumns) { index ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ResumeSpacing)) {
                columns.getOrNull(index)?.forEach { item -> ResumeCard(item, row, Modifier.fillMaxWidth()) { onPlayItem(item) } }
            }
        }
    }
}

@Composable
private fun ResumeHero(item: MediaItem, row: HomeRow, modifier: Modifier, onClick: () -> Unit) {
    Artwork(
        item.wideArtUrl,
        item.headline,
        modifier,
        radius = ArclightRadius.xl,
        onClick = onClick,
        onLongClick = itemMenuOpener(item, row),
    ) {
        Box(Modifier.fillMaxSize().background(ArtShade))
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(ArclightSpace.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(item.headline, style = ArclightTheme.typography.title, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                item.resumeLabel?.let { Text(it, style = ArclightTheme.typography.secondary, color = Color.White.copy(alpha = 0.85f), maxLines = 2) }
            }
            RingPlayButton(onClick, size = 64.dp, progress = item.progressFraction ?: 0f)
        }
    }
}

@Composable
private fun ResumePosterHero(item: MediaItem, row: HomeRow, modifier: Modifier, onClick: () -> Unit) {
    Artwork(
        item.portraitArtUrl ?: item.wideArtUrl,
        item.headline,
        modifier,
        radius = ArclightRadius.xl,
        onClick = onClick,
        onLongClick = itemMenuOpener(item, row),
    ) {
        Box(Modifier.fillMaxSize().background(ArtShade))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(ArclightSpace.l)) {
            RingPlayButton(onClick, size = 52.dp, progress = item.progressFraction ?: 0f)
            Text(
                item.headline,
                style = ArclightTheme.typography.title,
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = ArclightSpace.s),
            )
            item.resumeLabel?.let { Text(it, style = ArclightTheme.typography.secondary, color = Color.White.copy(alpha = 0.85f), maxLines = 2) }
        }
    }
}

@Composable
private fun ResumeCard(item: MediaItem, row: HomeRow, modifier: Modifier, onClick: () -> Unit) {
    Artwork(
        item.wideArtUrl,
        item.headline,
        modifier.aspectRatio(WIDE_RATIO),
        radius = ArclightRadius.l,
        onClick = onClick,
        onLongClick = itemMenuOpener(item, row),
    ) {
        Box(Modifier.fillMaxSize().background(ArtShade))
        Column(Modifier.align(Alignment.BottomStart).padding(start = ArclightSpace.s, end = ArclightSpace.s, bottom = ArclightSpace.s)) {
            Text(item.headline, style = ArclightTheme.typography.bodyStrong, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            item.episodeLabel?.let { CardCaption(it) }
            item.timeLeftLabel?.let { CardCaption(it) }
        }
        item.progressFraction?.let { Filament(it, Modifier.align(Alignment.BottomStart)) }
    }
}

@Composable
private fun CardCaption(text: String) {
    Text(text, style = ArclightTheme.typography.secondary, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun ItemsRow(row: HomeSection.Items, showsMediaBadges: Boolean, onOpenItem: (MediaItem) -> Unit, onSeeAll: (HomeSeeAll) -> Unit) {
    Column(Modifier.padding(top = ArclightSpace.xxl)) {
        val window = LocalWindowLayout.current
        SectionHeader(row.title, inset = window.inset) { SeeAllLink { onSeeAll(row.seeAll) } }
        PosterStrip(
            row.items,
            showsMediaBadges,
            onOpenItem,
            row.row,
            visibleCount = window.fitColumns(PosterMinWidth, ArclightSpace.l).takeIf { window.isTablet },
        )
    }
}
