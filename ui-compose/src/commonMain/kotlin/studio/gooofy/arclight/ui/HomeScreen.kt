package studio.gooofy.arclight.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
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
import studio.gooofy.arclight.features.library.presentation.HomeServerMenu
import studio.gooofy.arclight.features.library.presentation.HomeState
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.episodeLabel
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.progressFraction
import studio.gooofy.arclight.features.library.presentation.resumeLabel
import studio.gooofy.arclight.features.library.presentation.timeLeftLabel
import studio.gooofy.arclight.features.library.presentation.title
import studio.gooofy.arclight.features.profiles.presentation.ProfileTile
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.AvatarRing
import studio.gooofy.arclight.ui.components.Filament
import studio.gooofy.arclight.ui.components.GlowingCaret
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListRow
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
import studio.gooofy.arclight.ui.components.SeeAllLink
import studio.gooofy.arclight.ui.components.SplashHandoff
import studio.gooofy.arclight.ui.components.Toast
import studio.gooofy.arclight.ui.components.WIDE_RATIO
import studio.gooofy.arclight.ui.components.Wordmark
import studio.gooofy.arclight.ui.components.fadesUnderStatusBar
import studio.gooofy.arclight.ui.components.rememberRowReveal
import studio.gooofy.arclight.ui.components.rowArrival
import studio.gooofy.arclight.ui.components.withTop
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val HERO_SPAN = 2
private val ResumeSpacing = 14.dp
private const val RESUME_COLUMNS = 2
private const val BENTO_COLUMNS = 2
private const val BENTO_HERO_SHARE = 1.55f
private val PosterMinWidth = 120.dp
private val StatusBarFadeDistance = 80.dp
private val ArtShade = Brush.verticalGradient(0.15f to Color.Transparent, 0.6f to Color.Black.copy(alpha = 0.55f), 1f to Color.Black.copy(alpha = 0.85f))

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    greeting: String,
    showsMediaBadges: Boolean,
    isCarouselOn: Boolean,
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
    val showsCarousel = isCarouselOn && state.picks.isNotEmpty()
    Box(Modifier.fillMaxSize().pageTint(tint, isShown = showsCarousel && tintsPage)) {
        val wordmarkSpot = Modifier.onGloballyPositioned {
            if (SplashHandoff.isShowing && listState.isAtTop) SplashHandoff.landing = it.boundsInWindow()
        }
        val header = @Composable {
            HomeHeader(showsWordmark, wordmarkSpot, profile, onProfiles, state.serverMenu) { viewModel.onAction(HomeAction.ChooseServer(it)) }
        }
        LazyColumn(Modifier.fillMaxSize().fadesUnderStatusBar(contentPadding.calculateTopPadding()) { listState.leavingTop(fadeDistance) }, listState, contentPadding = if (showsCarousel) contentPadding.withTop(0.dp) else contentPadding) {
            if (showsCarousel) {
                item {
                    HomeCarousel(state.picks, contentPadding.calculateTopPadding(), tint, onPlayItem, onOpenItem, header)
                }
            } else {
                if (showsWordmark || profile != null || state.serverMenu != null) item { header() }
                item { Greeting(greeting, state.servers.size) }
            }
            if (state.isOffTheAir) {
                item {
                    OffTheAirCard(
                        HomeCopy.OFF_THE_AIR,
                        state.unreachableNotice.orEmpty(),
                        HomeCopy.TRY_AGAIN,
                        HomeCopy.TUNING_IN,
                        state.isRetrying,
                        onRetry = { viewModel.onAction(HomeAction.Retry) },
                        modifier = Modifier.padding(horizontal = ArclightSpace.l, vertical = ArclightSpace.xl),
                    )
                }
            }
            itemsIndexed(state.sections) { index, section ->
                Box(Modifier.rowArrival(reveal, index)) {
                    when (section) {
                        is HomeSection.ContinueWatching -> ContinueWatching(section.items, section.row, onPlayItem)
                        is HomeSection.Items -> ItemsRow(section, showsMediaBadges, onOpenItem, onSeeAll)
                    }
                }
            }
            item { EditHomeButton(onEditHome) }
        }
        HomeToast(state, Modifier.align(Alignment.BottomCenter).padding(contentPadding)) { viewModel.onAction(HomeAction.Refresh) }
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
private fun HomeHeader(showsWordmark: Boolean, wordmarkSpot: Modifier, profile: ProfileTile?, onProfiles: () -> Unit, serverMenu: HomeServerMenu?, onChooseServer: (String?) -> Unit) {
    HeaderRow {
        if (showsWordmark) Wordmark(wordmarkSpot.alpha(if (SplashHandoff.isShowing && !LocalReducesMotion.current) 0f else 1f))
        Spacer(Modifier.weight(1f))
        serverMenu?.let { HomeServerButton(it, onChooseServer) }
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
private fun ContinueWatching(items: List<MediaItem>, row: HomeRow, onPlayItem: (MediaItem) -> Unit) {
    val window = LocalWindowLayout.current
    val inset = window.cardInset
    val hero = items.first()
    val cards = items.drop(1)
    Column(Modifier.padding(top = ArclightSpace.xxl), verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        SectionHeader(row.title, inset = window.inset)
        if (window.isTablet) {
            ResumeBento(hero, cards.chunked(HERO_SPAN), row, inset, onPlayItem)
        } else {
            val rows = if (cards.size > RESUME_COLUMNS) 2 else 1
            val pages = cards.chunked(rows).chunked(RESUME_COLUMNS)
            val pagerState = rememberPagerState { pages.size }
            Column(verticalArrangement = Arrangement.spacedBy(ResumeSpacing), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.padding(horizontal = inset)) {
                    ResumeHero(hero, row, PhoneResumeHero, Modifier.fillMaxWidth().aspectRatio(WIDE_RATIO)) { onPlayItem(hero) }
                }
                PagedRow(pagerState, inset, ResumeSpacing) { page ->
                    ResumePage(pages[page], row, RESUME_COLUMNS, onPlayItem)
                }
            }
        }
    }
}

@Composable
private fun ResumeBento(hero: MediaItem, cardColumns: List<List<MediaItem>>, row: HomeRow, inset: Dp, onPlayItem: (MediaItem) -> Unit) {
    val listState = rememberLazyListState()
    BoxWithConstraints {
        val gridWidth = maxWidth - inset * 2
        val cardWidth = (gridWidth - ResumeSpacing * BENTO_COLUMNS) / (BENTO_HERO_SHARE + BENTO_COLUMNS)
        val heroWidth = cardWidth * BENTO_HERO_SHARE
        val heroHeight = cardWidth / WIDE_RATIO * HERO_SPAN + ResumeSpacing
        val stripWidth = heroWidth + (cardWidth + ResumeSpacing) * cardColumns.size
        val density = LocalDensity.current
        Column(verticalArrangement = Arrangement.spacedBy(ResumeSpacing), horizontalAlignment = Alignment.CenterHorizontally) {
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = inset),
                horizontalArrangement = Arrangement.spacedBy(ResumeSpacing),
                flingBehavior = rememberSnapFlingBehavior(listState),
            ) {
                item { ResumeHero(hero, row, TabletResumeHero, Modifier.size(heroWidth, heroHeight)) { onPlayItem(hero) } }
                items(cardColumns) { column ->
                    Column(Modifier.width(cardWidth), verticalArrangement = Arrangement.spacedBy(ResumeSpacing)) {
                        column.forEach { item -> ResumeCard(item, row, Modifier.fillMaxWidth()) { onPlayItem(item) } }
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
private fun ResumePage(columns: List<List<MediaItem>>, row: HomeRow, visibleColumns: Int, onPlayItem: (MediaItem) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ResumeSpacing)) {
        repeat(visibleColumns) { index ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ResumeSpacing)) {
                columns.getOrNull(index)?.forEach { item -> ResumeCard(item, row, Modifier.fillMaxWidth()) { onPlayItem(item) } }
            }
        }
    }
}

private class ResumeHeroSize(val logoHeight: Dp, val play: Dp, val padding: Dp)

private val TabletResumeHero = ResumeHeroSize(40.dp, 60.dp, 18.dp)
private val PhoneResumeHero = ResumeHeroSize(30.dp, 48.dp, 14.dp)
private val ResumeLogoWidth = 240.dp

@Composable
private fun ResumeHero(item: MediaItem, row: HomeRow, size: ResumeHeroSize, modifier: Modifier, onClick: () -> Unit) {
    Artwork(
        item.titlelessArtUrl,
        item.headline,
        modifier,
        radius = ArclightRadius.xl,
        onClick = onClick,
        onLongClick = itemMenuOpener(item, row),
    ) {
        Box(Modifier.fillMaxSize().background(ArtShade))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(size.padding), verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
                    val logo = item.logoUrl
                    if (logo != null) {
                        Logo(logo, item.headline, size.logoHeight, Modifier, Alignment.CenterStart, maxWidth = ResumeLogoWidth, titleStyle = ArclightTheme.typography.title.copy(color = Color.White), background = Color.Black)
                    } else {
                        Text(item.headline, style = ArclightTheme.typography.title, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    item.resumeLabel?.let { Text(it, style = ArclightTheme.typography.secondary, color = Color.White.copy(alpha = 0.85f), maxLines = 2) }
                }
                RingPlayButton(onClick, size = size.play, progress = item.progressFraction ?: 0f)
            }
            item.progressFraction?.let { Filament(it, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun ResumeCard(item: MediaItem, row: HomeRow, modifier: Modifier, onClick: () -> Unit) {
    Artwork(
        item.titlelessArtUrl,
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
            item.timeLeftLabel?.let { RollingText(it, captionStyle) }
        }
        item.progressFraction?.let { Filament(it, Modifier.align(Alignment.BottomStart)) }
    }
}

@Composable
private fun CardCaption(text: String) {
    Text(text, style = captionStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

private val captionStyle: TextStyle
    @Composable get() = ArclightTheme.typography.secondary.copy(color = Color.White.copy(alpha = 0.85f))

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
            visibleCount = window.fitColumns(if (row.isLandscape) LandscapePosterWidth else PosterMinWidth, ArclightSpace.l).takeIf { window.isTablet },
            isLandscape = row.isLandscape,
        )
    }
}

@Composable
private fun HomeToast(state: HomeState, modifier: Modifier, onRetry: () -> Unit) {
    val notice = state.unreachableNotice?.takeUnless { state.isOffTheAir }
    val text = notice ?: HomeCopy.BACK_ON_AIR.takeIf { state.isBackOnAir }
    AnimatedVisibility(text != null, modifier, enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it }) {
        var shown by remember { mutableStateOf(text.orEmpty()) }
        text?.let { shown = it }
        Toast(shown, actionLabel = HomeCopy.TRY_AGAIN.takeIf { notice != null }, onAction = onRetry)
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

