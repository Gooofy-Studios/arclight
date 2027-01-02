package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.features.library.presentation.badges
import studio.gooofy.arclight.features.library.presentation.durationLabel
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.timeLeftLabel
import studio.gooofy.arclight.ui.Logo
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val LogoHeight = 59.dp
private val LogoMaxWidth = 320.dp
private val InfoWidth = 410.dp
private val OverviewWidth = 380.dp
private val ChipShape = RoundedCornerShape(5.dp)
private val ClockShadeRadius = 190.dp
private const val CHIP_LINE_ALPHA = 0.33f

@Composable
fun TvBackdrop(item: MediaItem, modifier: Modifier = Modifier) {
    val bg = ArclightTheme.colors.bg
    AsyncImage(
        item.titlelessArtUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(780.dp, 439.dp)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(Brush.horizontalGradient(0f to bg.copy(alpha = 0.8f), 0.55f to Color.Transparent))
                drawClockShade(bg)
                drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.42f to Color.Black), blendMode = BlendMode.DstIn)
                drawRect(Brush.verticalGradient(0.3f to Color.Black, 0.72f to Color.Black.copy(alpha = 0.35f), 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            },
    )
}

@Composable
fun TvFullBackdrop(item: MediaItem, modifier: Modifier = Modifier) {
    val bg = ArclightTheme.colors.bg
    AsyncImage(
        item.titlelessArtUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(960.dp, 480.dp)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(Brush.horizontalGradient(0f to bg.copy(alpha = 0.92f), 0.3f to bg.copy(alpha = 0.72f), 0.66f to Color.Transparent))
                drawClockShade(bg)
                drawRect(Brush.verticalGradient(0.5f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            },
    )
}

private fun DrawScope.drawClockShade(color: Color) {
    drawRect(Brush.radialGradient(0f to color.copy(alpha = 0.8f), 0.4f to color.copy(alpha = 0.55f), 1f to Color.Transparent, center = Offset(size.width, 0f), radius = ClockShadeRadius.toPx()))
}

@Composable
fun TvTitleInfo(item: MediaItem, modifier: Modifier = Modifier) {
    Column(modifier.width(InfoWidth), Arrangement.spacedBy(11.dp)) {
        TvTitleLogo(item, LogoHeight)
        if (item.type == MediaItemType.Episode) Text(item.episodeLine, style = TvText.episode, maxLines = 1, overflow = TextOverflow.Ellipsis)
        TitleFacts(item)
        item.overview?.let { Text(it, Modifier.width(OverviewWidth), style = TvText.overview, maxLines = if (item.type == MediaItemType.Episode) 2 else 3, overflow = TextOverflow.Ellipsis) }
    }
}

@Composable
fun TvTitleLogo(item: MediaItem, height: Dp) {
    val logo = item.logoUrl
    if (logo == null) {
        Text(item.headline, style = TvText.heading, maxLines = 2, overflow = TextOverflow.Ellipsis)
    } else {
        Logo(logo, item.headline, height, Modifier.height(height), Alignment.CenterStart, LogoMaxWidth, TvText.heading)
    }
}

@Composable
private fun TitleFacts(item: MediaItem) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        val length = item.timeLeftLabel ?: item.runtimeSeconds?.let(::durationLabel)
        listOfNotNull(length, item.year?.toString()).forEach { Text(it, style = TvText.overview, maxLines = 1) }
        item.badges.forEach { TvChip(it) }
    }
}

@Composable
fun TvChip(text: String) {
    val line = ArclightTheme.colors.text.copy(alpha = CHIP_LINE_ALPHA)
    Text(text, Modifier.border(1.dp, line, ChipShape).padding(horizontal = 7.dp, vertical = 2.dp), style = TvText.chip, maxLines = 1)
}

private val MediaItem.episodeLine: String
    get() = listOfNotNull(seasonNumber?.let { "Season $it" }, episodeNumber?.let { "Episode $it" }).joinToString(", ").ifEmpty { title }
