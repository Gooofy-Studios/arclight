package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.HomePick
import studio.gooofy.arclight.features.library.presentation.PickLoop
import studio.gooofy.arclight.features.library.presentation.facts
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.pickPosition
import studio.gooofy.arclight.features.library.presentation.resumeFraction
import studio.gooofy.arclight.features.library.presentation.tag
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.LocalReducesMotion
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.ResolvingImage
import studio.gooofy.arclight.ui.components.RingPlayButton
import studio.gooofy.arclight.ui.components.TuningDial
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private class CarouselSize(
    val height: Dp,
    val inset: Dp,
    val bottom: Dp,
    val logoHeight: Dp,
    val logoWidth: Dp,
    val play: Dp,
    val dialWidth: Dp,
    val showsBlurb: Boolean,
)

private val TabletCarousel = CarouselSize(600.dp, 40.dp, 70.dp, 70.dp, 420.dp, 60.dp, 220.dp, showsBlurb = true)
private val PhoneCarousel = CarouselSize(430.dp, 20.dp, 40.dp, 44.dp, 230.dp, 48.dp, 96.dp, showsBlurb = false)
private val ContentMaxWidth = 520.dp
private val BlurbMaxWidth = 460.dp
private const val BLURB_LINES = 3

private const val ADVANCE_MILLIS = 6_000L
private const val REPLACE_MILLIS = 700

@Composable
fun HomeCarousel(
    picks: List<HomePick>,
    topInset: Dp,
    tint: PageTint,
    onPlay: (MediaItem) -> Unit,
    onOpen: (MediaItem) -> Unit,
    header: @Composable () -> Unit,
) {
    val size = if (LocalWindowLayout.current.isTablet) TabletCarousel else PhoneCarousel
    val loop = remember(picks.size) { PickLoop(picks.size) }
    val pagerState = key(picks.size) { rememberPagerState(loop.startPage) { loop.pageCount } }
    val pickAt = { page: Int -> picks[loop.pickAt(page)] }
    AutoAdvance(pagerState, loop)
    TintFollowsPages(pagerState, picks, pickAt, tint)
    Box(Modifier.fillMaxWidth().height(size.height + topInset)) {
        PickBackdrops(pagerState, pickAt)
        HorizontalPager(pagerState, Modifier.fillMaxSize()) { page ->
            PickPage(pickAt(page), size, onPlay, onOpen)
        }
        Box(Modifier.padding(top = topInset)) { header() }
        PickDial({ loop.dialAt(pagerState.position.toDouble()).toFloat() }, picks.size, size, Modifier.align(Alignment.BottomEnd))
    }
}

@Composable
private fun AutoAdvance(pagerState: PagerState, loop: PickLoop) {
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    val reducesMotion = LocalReducesMotion.current
    LaunchedEffect(pagerState, pagerState.settledPage, isDragged) {
        if (isDragged || pagerState.pageCount < 2) return@LaunchedEffect
        delay(ADVANCE_MILLIS)
        val next = loop.nextPage(pagerState.settledPage)
        val isNeighbour = next == pagerState.settledPage + 1
        if (reducesMotion || !isNeighbour) pagerState.scrollToPage(next) else pagerState.animateScrollToPage(next, animationSpec = tween(REPLACE_MILLIS))
    }
}

@Composable
private fun TintFollowsPages(pagerState: PagerState, picks: List<HomePick>, pickAt: (Int) -> HomePick, tint: PageTint) {
    val tints = rememberArtworkTints(picks.mapNotNull { it.item.titlelessArtUrl })
    DisposableEffect(pagerState, picks, tints) {
        tint.color = { blendedTint(pagerState.position) { page -> pickAt(page).item.titlelessArtUrl?.let(tints::get) } }
        onDispose {
            val last = tint.color()
            tint.color = { last }
        }
    }
}

private fun blendedTint(position: Float, tintOf: (Int) -> Color?): Color? {
    val lower = floor(position).toInt()
    val from = tintOf(lower) ?: tintOf(lower + 1) ?: return null
    return lerp(from, tintOf(lower + 1) ?: from, position - lower)
}

private val PagerState.position: Float get() = currentPage + currentPageOffsetFraction

@Composable
private fun PickBackdrops(pagerState: PagerState, pickAt: (Int) -> HomePick) {
    val colors = ArclightTheme.colors
    val lower by remember(pagerState) { derivedStateOf { floor(pagerState.position).toInt() } }
    Box(Modifier.fillMaxSize().fadingBottom()) {
        for (page in lower - 1..lower + 2) {
            key(page) {
                ResolvingImage(
                    pickAt(page).item.titlelessArtUrl,
                    contentDescription = null,
                    Modifier.fillMaxSize().revealedFromEnd { pagerState.position - (page - 1) },
                    alignment = BackdropFocus,
                    labelsMissing = true,
                )
            }
        }
        Box(Modifier.fillMaxSize().drawBehind { drawShades(colors.bg) })
    }
}

private fun Modifier.revealedFromEnd(fraction: () -> Float): Modifier = drawWithContent {
    val shown = fraction()
    val isCovered = shown >= 2f
    if (shown <= 0f || isCovered) return@drawWithContent
    clipRect(left = size.width * (1 - shown.coerceAtMost(1f))) { this@drawWithContent.drawContent() }
}

@Composable
private fun PickPage(pick: HomePick, size: CarouselSize, onPlay: (MediaItem) -> Unit, onOpen: (MediaItem) -> Unit) {
    Box(Modifier.fillMaxSize()) {
        PickDetails(pick, size, onPlay, onOpen, Modifier.align(Alignment.BottomStart).padding(end = size.dialWidth + ArclightSpace.l))
    }
}

private val BackdropFocus = BiasAlignment(0.2f, -0.4f)

private val BottomFade = Brush.verticalGradient(0f to Color.Black, 0.45f to Color.Black, 0.7f to Color.Black.copy(alpha = 0.55f), 0.88f to Color.Black.copy(alpha = 0.15f), 1f to Color.Transparent)

private fun Modifier.fadingBottom(): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
    drawContent()
    drawRect(BottomFade, blendMode = BlendMode.DstIn)
}

private fun DrawScope.drawShades(bg: Color) {
    drawRect(Brush.horizontalGradient(0f to bg.copy(alpha = 0.88f), 0.4f to bg.copy(alpha = 0.65f), 0.75f to Color.Transparent))
    drawRect(Brush.verticalGradient(0f to bg.copy(alpha = 0.8f), 0.26f to Color.Transparent))
}

@Composable
private fun PickDetails(pick: HomePick, size: CarouselSize, onPlay: (MediaItem) -> Unit, onOpen: (MediaItem) -> Unit, modifier: Modifier) {
    val colors = ArclightTheme.colors
    val item = pick.item
    Column(
        modifier.padding(start = size.inset, end = size.inset, bottom = size.bottom).widthIn(max = ContentMaxWidth),
        verticalArrangement = Arrangement.spacedBy(if (size.showsBlurb) 12.dp else 9.dp),
    ) {
        Text(pick.tag.uppercase(), style = ArclightTheme.typography.caption.copy(letterSpacing = 0.14.em, fontWeight = FontWeight.SemiBold), color = colors.accent, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = size.logoWidth))
        val logo = item.logoUrl
        if (logo != null) {
            Logo(logo, item.headline, size.logoHeight, Modifier, Alignment.CenterStart, maxWidth = size.logoWidth)
        } else {
            Text(item.headline, style = ArclightTheme.typography.largeTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(pick.facts, style = ArclightTheme.typography.secondary, color = colors.text.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (size.showsBlurb) {
            item.overview?.let {
                Text(it, style = ArclightTheme.typography.body, color = colors.text.copy(alpha = 0.85f), maxLines = BLURB_LINES, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = BlurbMaxWidth))
            }
        }
        PickActions(pick, size, onPlay, onOpen)
    }
}

@Composable
private fun PickActions(pick: HomePick, size: CarouselSize, onPlay: (MediaItem) -> Unit, onOpen: (MediaItem) -> Unit) {
    Row(Modifier.padding(top = ArclightSpace.xxs), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        val target = pick.playTarget
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            RingPlayButton({ target?.let(onPlay) }, size = size.play, progress = target?.resumeFraction ?: 0f)
            Text("Play", style = ArclightTheme.typography.bodyStrong)
        }
        if (size.showsBlurb) {
            ArclightButton("Details", { onOpen(pick.item) }, style = ButtonStyle.Secondary, icon = ArclightIcons.Info, isCompact = true)
        } else {
            CircleButton(ArclightIcons.Info, "Details", { onOpen(pick.item) })
        }
    }
}

@Composable
private fun PickDial(position: () -> Float, count: Int, size: CarouselSize, modifier: Modifier) {
    val index by remember(position, count) { derivedStateOf { position().roundToInt() % count } }
    Column(
        modifier.padding(end = size.inset, bottom = size.bottom + 4.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(pickPosition(index, count), style = ArclightTheme.typography.caption.copy(fontFeatureSettings = "tnum", letterSpacing = 0.1.em), color = ArclightTheme.colors.muted)
        TuningDial(count, position, Modifier.width(size.dialWidth))
    }
}
