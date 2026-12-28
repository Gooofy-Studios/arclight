package studio.gooofy.arclight.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeCopy
import studio.gooofy.arclight.features.library.presentation.HomeSection
import studio.gooofy.arclight.features.library.presentation.HomeSeeAll
import studio.gooofy.arclight.features.library.presentation.HomeState
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.episodeLabel
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.progressFraction
import studio.gooofy.arclight.features.library.presentation.resumeFraction
import studio.gooofy.arclight.features.library.presentation.timeLeftLabel
import studio.gooofy.arclight.features.library.presentation.title
import studio.gooofy.arclight.features.profiles.presentation.ProfileTile
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.AvatarRing
import studio.gooofy.arclight.ui.components.Filament
import studio.gooofy.arclight.ui.components.GlowingCaret
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.LoadingPosters
import studio.gooofy.arclight.ui.components.LocalReducesMotion
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.OffTheAirCard
import studio.gooofy.arclight.ui.components.OnTabReselected
import studio.gooofy.arclight.ui.components.PagedRow
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.components.RingPlayButton
import studio.gooofy.arclight.ui.components.RollingText
import studio.gooofy.arclight.ui.components.ScrollBar
import studio.gooofy.arclight.ui.components.SectionHeader
import studio.gooofy.arclight.ui.components.TextLink
import studio.gooofy.arclight.ui.components.SplashHandoff
import studio.gooofy.arclight.ui.components.Toast
import studio.gooofy.arclight.ui.components.WIDE_RATIO
import studio.gooofy.arclight.ui.components.Wordmark
import studio.gooofy.arclight.ui.components.pressable
import studio.gooofy.arclight.ui.components.rememberPressAnchor
import studio.gooofy.arclight.ui.components.rememberRowReveal
import studio.gooofy.arclight.ui.components.rowArrival
import studio.gooofy.arclight.ui.components.shadesStatusBar
import studio.gooofy.arclight.ui.components.withTop
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val HERO_SPAN = 2
private val ResumeSpacing = 14.dp
private const val RESUME_COLUMNS = 2
private const val BENTO_COLUMNS = 2
private const val LOADING_SHARE = 0.7f
private val PosterMinWidth = 120.dp
private val StatusBarFadeDistance = 80.dp

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    greeting: String,
    showsMediaBadges: Boolean,
    isCarouselOn: Boolean,
    carouselResumes: Boolean,
    resumeCardsPlay: Boolean,
    tintsPage: Boolean,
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
    val reveal = rememberRowReveal(isReady = state.sections.isNotEmpty())
    val listState = rememberLazyListState()
    val tint = remember { PageTint() }
    val fadeDistance = with(LocalDensity.current) { StatusBarFadeDistance.toPx() }
    OnTabReselected { listState.animateScrollToItem(0) }
    val picks = state.carouselPicks(carouselResumes)
    val showsCarousel = isCarouselOn && picks.isNotEmpty()
    Box(Modifier.fillMaxSize().pageTint(tint, isShown = showsCarousel && tintsPage)) {
        val wordmarkSpot = Modifier.onGloballyPositioned {
            if (SplashHandoff.isShowing && listState.isAtTop) SplashHandoff.landing = it.boundsInWindow()
        }
        val header = @Composable {
            HomeHeader(showsWordmark, wordmarkSpot, profile, onProfiles, state, viewModel::onAction)
        }
        LazyColumn(Modifier.fillMaxSize().shadesStatusBar(contentPadding.calculateTopPadding()) { listState.leavingTop(fadeDistance) }, listState, contentPadding = if (showsCarousel) contentPadding.withTop(0.dp) else contentPadding) {
            if (showsCarousel) {
                item {
                    HomeCarousel(picks, contentPadding.calculateTopPadding(), tint, onPlayItem, onOpenItem, header)
                }
            } else {
                if (showsWordmark || profile != null || state.serverMenu != null || state.outageNotice != null) item { header() }
                if (!state.isAwaitingRows) item { Greeting(greeting, serverCount = if (state.isOffTheAir) 0 else state.servers.size) }
            }
            state.offTheAirNotice?.let { notice ->
                item {
                    OffTheAirCard(
                        HomeCopy.OFF_THE_AIR,
                        notice,
                        HomeCopy.TRY_AGAIN,
                        HomeCopy.TUNING_IN,
                        state.isRetrying,
                        onRetry = { viewModel.onAction(HomeAction.Retry) },
                        modifier = Modifier.padding(horizontal = ArclightSpace.l, vertical = ArclightSpace.xl),
                    )
                }
            }
            if (state.isAwaitingRows) {
                item { if (showsCarousel) LoadingPosters(Modifier.padding(top = ArclightSpace.xxl)) else LibraryLoading(Modifier.fillParentMaxHeight(LOADING_SHARE)) }
            }
            itemsIndexed(state.sections) { index, section ->
                Box(Modifier.rowArrival(reveal, index)) {
                    when (section) {
                        is HomeSection.ContinueWatching -> ContinueWatching(section.items, section.row, if (resumeCardsPlay) onPlayItem else onOpenItem, onPlayItem)
                        is HomeSection.Items -> ItemsRow(section, showsMediaBadges, onOpenItem, onSeeAll)
                    }
                }
            }
            if (!state.isAwaitingRows) item { EditHomeButton(onEditHome) }
        }
        HomeToast(state, Modifier.align(Alignment.BottomCenter).padding(contentPadding), viewModel::onAction)
    }
}

private val LazyListState.isAtTop: Boolean
    get() = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

private fun LazyListState.leavingTop(distance: Float): Float =
    if (firstVisibleItemIndex > 0) 1f else (firstVisibleItemScrollOffset / distance).coerceAtMost(1f)

@Composable
private fun EditHomeButton(onClick: () -> Unit) {
    val inset = LocalWindowLayout.current.cardInset
    ListCard(Modifier.padding(start = inset, end = inset, top = ArclightSpace.xxl, bottom = ArclightSpace.xl)) {
        ListRow("Edit home screen", subtitle = "Reorder, hide or add rows", icon = ArclightIcons.Layout, onClick = onClick)
    }
}

@Composable
private fun HomeHeader(showsWordmark: Boolean, wordmarkSpot: Modifier, profile: ProfileTile?, onProfiles: () -> Unit, state: HomeState, onAction: (HomeAction) -> Unit) {
    HeaderRow {
        if (showsWordmark) Wordmark(wordmarkSpot.alpha(if (SplashHandoff.isShowing && !LocalReducesMotion.current) 0f else 1f))
        Box(Modifier.weight(1f), Alignment.CenterEnd) {
            val menu = state.serverMenu
            val outage = state.outageNotice
            when {
                menu != null -> HomeServerButton(menu, outage, onRetry = { onAction(HomeAction.Retry) }) { onAction(HomeAction.ChooseServer(it)) }
                outage != null -> HomeOutageButton(outage) { onAction(HomeAction.Retry) }
            }
        }
        profile?.let { ProfileButton(it, onProfiles) }
    }
}

@Composable
private fun HeaderRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(start = ArclightSpace.xl, end = ArclightSpace.xl, top = ArclightSpace.xs),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun ProfileButton(profile: ProfileTile, onClick: () -> Unit) {
    AvatarRing { ProfileFace(profile.initial, profile.avatar, Modifier.clip(CircleShape).clickable(onClickLabel = "Switch profile", onClick = onClick), size = 38.dp) }
}

@Composable
private fun Greeting(greeting: String, serverCount: Int) {
    val inset = LocalWindowLayout.current.inset
    Column(Modifier.padding(start = inset, end = inset, top = ArclightSpace.l)) {
        TypedGreeting(greeting)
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
private fun ContinueWatching(items: List<MediaItem>, row: HomeRow, onOpenItem: (MediaItem) -> Unit, onPlayItem: (MediaItem) -> Unit) {
    val window = LocalWindowLayout.current
    val inset = window.cardInset
    val hero = items.first()
    val cards = items.drop(1)
    Column(Modifier.padding(top = ArclightSpace.xxl), verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        SectionHeader(row.title, inset = window.inset)
        if (window.isTablet) {
            ResumeBento(hero, cards.chunked(HERO_SPAN), row, inset, onOpenItem, onPlayItem)
        } else {
            val rows = if (cards.size > RESUME_COLUMNS) 2 else 1
            val pages = cards.chunked(rows).chunked(RESUME_COLUMNS)
            val pagerState = rememberPagerState { pages.size }
            Column(verticalArrangement = Arrangement.spacedBy(ResumeSpacing), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.padding(horizontal = inset)) {
                    ResumeHero(hero, row, PhoneResumeHero, Modifier.fillMaxWidth(), onOpenItem, onPlayItem)
                }
                PagedRow(pagerState, inset, ResumeSpacing) { page ->
                    ResumePage(pages[page], row, RESUME_COLUMNS, onOpenItem)
                }
            }
        }
    }
}

@Composable
private fun ResumeBento(hero: MediaItem, cardColumns: List<List<MediaItem>>, row: HomeRow, inset: Dp, onOpenItem: (MediaItem) -> Unit, onPlayItem: (MediaItem) -> Unit) {
    val listState = rememberLazyListState()
    BoxWithConstraints {
        val gridWidth = maxWidth - inset * 2
        val rowGapWidth = (ResumeSpacing + resumeCaptionHeight()) * WIDE_RATIO
        val cardWidth = (gridWidth - ResumeSpacing * BENTO_COLUMNS - rowGapWidth) / (HERO_SPAN + BENTO_COLUMNS)
        val heroWidth = cardWidth * HERO_SPAN + rowGapWidth
        val stripWidth = heroWidth + (cardWidth + ResumeSpacing) * cardColumns.size
        val density = LocalDensity.current
        Column(verticalArrangement = Arrangement.spacedBy(ResumeSpacing), horizontalAlignment = Alignment.CenterHorizontally) {
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = inset),
                horizontalArrangement = Arrangement.spacedBy(ResumeSpacing),
                flingBehavior = rememberSnapFlingBehavior(listState),
            ) {
                item { ResumeHero(hero, row, TabletResumeHero, Modifier.width(heroWidth), onOpenItem, onPlayItem) }
                items(cardColumns) { column ->
                    Column(Modifier.width(cardWidth), verticalArrangement = Arrangement.spacedBy(ResumeSpacing)) {
                        column.forEach { ResumeCard(it, row, onOpenItem) }
                    }
                }
            }
            val scrolled = stripOffset(listState.firstVisibleItemIndex, heroWidth, cardWidth) + with(density) { listState.firstVisibleItemScrollOffset.toDp() }
            ScrollBar(scrolled, stripWidth, gridWidth)
        }
    }
}

private fun stripOffset(index: Int, heroWidth: Dp, cardWidth: Dp): Dp =
    if (index == 0) 0.dp else heroWidth + ResumeSpacing + (cardWidth + ResumeSpacing) * (index - 1)

@Composable
private fun ResumePage(columns: List<List<MediaItem>>, row: HomeRow, visibleColumns: Int, onOpenItem: (MediaItem) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ResumeSpacing)) {
        repeat(visibleColumns) { index ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ResumeSpacing)) {
                columns.getOrNull(index)?.forEach { ResumeCard(it, row, onOpenItem) }
            }
        }
    }
}

private class ResumeHeroSize(val play: Dp, val padding: Dp)

private val TabletResumeHero = ResumeHeroSize(60.dp, 18.dp)
private val PhoneResumeHero = ResumeHeroSize(48.dp, 14.dp)
private val ResumeCaptionGap = 9.dp

@Composable
private fun ResumeHero(item: MediaItem, row: HomeRow, size: ResumeHeroSize, modifier: Modifier, onOpenItem: (MediaItem) -> Unit, onPlayItem: (MediaItem) -> Unit) {
    ResumeTile(item, row, ArclightRadius.xl, modifier, onOpenItem) {
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(size.padding), verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
            RingPlayButton({ onPlayItem(item) }, Modifier.align(Alignment.End), size.play, item.resumeFraction)
            item.progressFraction?.let { Filament(it, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun ResumeCard(item: MediaItem, row: HomeRow, onOpenItem: (MediaItem) -> Unit) {
    ResumeTile(item, row, ArclightRadius.l, Modifier.fillMaxWidth(), onOpenItem) {
        item.progressFraction?.let { Filament(it, Modifier.align(Alignment.BottomStart)) }
    }
}

@Composable
private fun ResumeTile(item: MediaItem, row: HomeRow, radius: Dp, modifier: Modifier, onOpenItem: (MediaItem) -> Unit, overlay: @Composable BoxScope.() -> Unit) {
    val anchor = rememberPressAnchor()
    Column(modifier.pressable(anchor, { onOpenItem(item) }, itemMenuOpener(item, row))) {
        Artwork(item.wideArtUrl, contentDescription = null, Modifier.fillMaxWidth().aspectRatio(WIDE_RATIO), radius, anchor = anchor, overlay = overlay)
        ResumeCaption(item)
    }
}

@Composable
private fun ResumeCaption(item: MediaItem) {
    Column(Modifier.height(resumeCaptionHeight()).padding(top = ResumeCaptionGap)) {
        Text(item.headline, style = ArclightTheme.typography.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
        item.episodeLabel?.let { Text(it, style = captionStyle, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        item.timeLeftLabel?.let { RollingText(it, captionStyle) }
    }
}

@Composable
private fun resumeCaptionHeight(): Dp {
    val measurer = rememberTextMeasurer()
    val lines = listOf(ArclightTheme.typography.bodyStrong, captionStyle, captionStyle)
    return with(LocalDensity.current) { lines.sumOf { measurer.measure("A", it).size.height }.toDp() } + ResumeCaptionGap
}

private val captionStyle: TextStyle
    @Composable get() = ArclightTheme.typography.secondary.copy(color = ArclightTheme.colors.muted)

@Composable
private fun ItemsRow(row: HomeSection.Items, showsMediaBadges: Boolean, onOpenItem: (MediaItem) -> Unit, onSeeAll: (HomeSeeAll) -> Unit) {
    Column(Modifier.padding(top = ArclightSpace.xxl)) {
        val window = LocalWindowLayout.current
        SectionHeader(row.title, inset = window.inset) { TextLink("See all") { onSeeAll(row.seeAll) } }
        PosterStrip(
            row.items,
            showsMediaBadges,
            onOpenItem,
            row.row,
            visibleCount = window.fitColumns(if (row.isLandscape) LandscapePosterWidth else PosterMinWidth, ArclightSpace.l).takeIf { window.isTablet },
            isLandscape = row.isLandscape,
        )
    }
}

@Composable
private fun HomeToast(state: HomeState, modifier: Modifier, onAction: (HomeAction) -> Unit) {
    val notice = state.toastNotice
    val text = notice ?: HomeCopy.BACK_ON_AIR.takeIf { state.isBackOnAir }
    AnimatedVisibility(text != null, modifier, enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it }) {
        var shown by remember { mutableStateOf(text.orEmpty()) }
        text?.let { shown = it }
        Toast(
            shown,
            actionLabel = HomeCopy.TRY_AGAIN.takeIf { notice != null },
            onAction = { onAction(HomeAction.Retry) },
            onDismiss = { onAction(HomeAction.DismissNotice) },
        )
    }
}

private var hasTypedGreeting = false
private val TypeStep = 45.milliseconds
private val GreetingCaretWidth = 3.dp
private val GreetingCaretHeight = 30.dp

@Composable
private fun TypedGreeting(text: String) {
    val reducesMotion = LocalReducesMotion.current
    var typed by remember { mutableIntStateOf(if (hasTypedGreeting || reducesMotion) text.length else 0) }
    LaunchedEffect(text) {
        while (typed < text.length) {
            delay(TypeStep)
            typed++
        }
        hasTypedGreeting = true
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text.take(typed), style = ArclightTheme.typography.largeTitle)
        if (typed < text.length) GlowingCaret(GreetingCaretWidth, GreetingCaretHeight, blinks = false)
    }
}

