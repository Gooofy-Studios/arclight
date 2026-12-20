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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import coil3.compose.AsyncImage
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.HomePick
import studio.gooofy.arclight.features.library.presentation.facts
import studio.gooofy.arclight.features.library.presentation.pickPosition
import studio.gooofy.arclight.features.library.presentation.tag
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.RingPlayButton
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

@Composable
fun HomeCarousel(picks: List<HomePick>, topInset: Dp, onPlay: (MediaItem) -> Unit, onOpen: (MediaItem) -> Unit, header: @Composable () -> Unit) {
    val size = if (LocalWindowLayout.current.isTablet) TabletCarousel else PhoneCarousel
    val pagerState = rememberPagerState { picks.size }
    Box(Modifier.fillMaxWidth().height(size.height + topInset)) {
        HorizontalPager(pagerState, Modifier.fillMaxSize()) { page -> PickBackdrop(picks[page].item) }
        Box(Modifier.padding(top = topInset)) { header() }
        PickDetails(picks[pagerState.currentPage], size, onPlay, onOpen, Modifier.align(Alignment.BottomStart))
        PickDial(pagerState.currentPage, picks.size, size, Modifier.align(Alignment.BottomEnd))
    }
}

@Composable
private fun PickBackdrop(item: MediaItem) {
    val colors = ArclightTheme.colors
    Box(Modifier.fillMaxSize().fadingBottom()) {
        AsyncImage(item.backdropUrl ?: item.wideArtUrl, contentDescription = null, contentScale = ContentScale.Crop, alignment = BackdropFocus, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().drawBehind { drawShades(colors.bg) })
    }
}

private val BackdropFocus = BiasAlignment(0.2f, -0.4f)

private val BottomFade = Brush.verticalGradient(0f to Color.Black, 0.45f to Color.Black, 0.7f to Color.Black.copy(alpha = 0.55f), 0.88f to Color.Black.copy(alpha = 0.15f), 1f to Color.Transparent)

private fun Modifier.fadingBottom(): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
    drawContent()
    drawRect(BottomFade, blendMode = BlendMode.DstIn)
}

private fun DrawScope.drawShades(bg: Color) {
    drawRect(Brush.horizontalGradient(0f to bg.copy(alpha = 0.88f), 0.4f to bg.copy(alpha = 0.5f), 0.7f to Color.Transparent))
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
        Text(pick.tag.uppercase(), style = ArclightTheme.typography.caption.copy(letterSpacing = 0.14.em, fontWeight = FontWeight.SemiBold), color = colors.accent)
        val logo = item.logoUrl
        if (logo != null) {
            Logo(logo, size.logoHeight, Modifier, Alignment.CenterStart, maxWidth = size.logoWidth)
        } else {
            Text(item.title, style = ArclightTheme.typography.largeTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(pick.facts, style = ArclightTheme.typography.secondary, color = colors.text.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (size.showsBlurb) {
            item.overview?.let {
                Text(it, style = ArclightTheme.typography.body, color = colors.text.copy(alpha = 0.7f), maxLines = BLURB_LINES, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = BlurbMaxWidth))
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
            RingPlayButton({ target?.let(onPlay) }, size = size.play)
            Text("Play", style = ArclightTheme.typography.bodyStrong)
        }
        if (size.showsBlurb) {
            ArclightButton("Details", { onOpen(pick.item) }, style = ButtonStyle.Secondary, icon = ArclightIcons.Info, isCompact = true)
        } else {
            CircleButton(ArclightIcons.Info, "Details", { onOpen(pick.item) })
        }
    }
}

private val TickWidth = 2.dp
private val CurrentTick = 22.dp
private val MajorTick = 12.dp
private val MinorTick = 7.dp
private const val MAJOR_EVERY = 3

@Composable
private fun PickDial(index: Int, count: Int, size: CarouselSize, modifier: Modifier) {
    val colors = ArclightTheme.colors
    Column(
        modifier.padding(end = size.inset, bottom = size.bottom + 4.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(pickPosition(index, count), style = ArclightTheme.typography.caption.copy(fontFeatureSettings = "tnum", letterSpacing = 0.1.em), color = colors.muted)
        Box(
            Modifier.width(size.dialWidth).height(CurrentTick).drawBehind {
                drawTicks(index, count, colors.text, colors.accentBright)
            },
        )
    }
}

private fun DrawScope.drawTicks(current: Int, count: Int, tick: Color, glow: Color) {
    val width = TickWidth.toPx()
    val gap = if (count > 1) (size.width - width) / (count - 1) else 0f
    for (index in 0 until count) {
        val height = when {
            index == current -> CurrentTick
            index % MAJOR_EVERY == 0 -> MajorTick
            else -> MinorTick
        }.toPx()
        val x = index * gap
        val color = if (index == current) glow else tick.copy(alpha = 0.35f)
        if (index == current) drawRoundRect(glow.copy(alpha = 0.3f), Offset(x - width * 2, size.height - height - width), Size(width * 5, height + width * 2), CornerRadius(width * 2))
        drawRoundRect(color, Offset(x, size.height - height), Size(width, height), CornerRadius(width / 2))
    }
}
