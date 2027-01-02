package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.koin.android.ext.android.get
import studio.gooofy.arclight.android.open
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.presentation.durationLabel
import studio.gooofy.arclight.features.library.presentation.episodeCode
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.isWatched
import studio.gooofy.arclight.features.library.presentation.landscapeArtUrl
import studio.gooofy.arclight.features.library.presentation.numberedTitle
import studio.gooofy.arclight.features.library.presentation.progressFraction
import studio.gooofy.arclight.features.library.presentation.timeLeftLabel
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.Filament
import studio.gooofy.arclight.ui.components.POSTER_RATIO
import studio.gooofy.arclight.ui.components.WIDE_RATIO
import studio.gooofy.arclight.ui.components.WatchedTick
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val CardRadius = 11.dp
private val CaptionHeight = 36.dp

data class TvCaption(val title: String, val detail: String?)

val MediaItem.titleCaption: TvCaption get() = TvCaption(title, year?.toString())

val MediaItem.resumeCaption: TvCaption
    get() = TvCaption(headline, listOfNotNull(episodeCode, timeLeftLabel).joinToString(", ").ifEmpty { year?.toString() })

val MediaItem.episodeCaption: TvCaption get() = TvCaption(numberedTitle, timeLeftLabel ?: runtimeSeconds?.let(::durationLabel))

@Composable
fun TvCard(
    item: MediaItem,
    onOpen: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = Dp.Unspecified,
    isWide: Boolean = false,
    imageUrl: String? = if (isWide) item.landscapeArtUrl else item.portraitArtUrl,
    caption: TvCaption? = null,
    row: HomeRow? = null,
    hasMenu: Boolean = true,
) {
    val menu = LocalTvItemMenu.current
    Column(if (width == Dp.Unspecified) Modifier.fillMaxWidth() else Modifier.width(width)) {
        TvPressable(
            { onOpen(item) },
            CardRadius,
            modifier.fillMaxWidth().aspectRatio(if (isWide) WIDE_RATIO else POSTER_RATIO),
            focusedContainer = Color.Transparent,
            onLongClick = { menu.open(item, row) }.takeIf { hasMenu },
        ) { _ ->
            Artwork(imageUrl, item.headline, Modifier.fillMaxSize(), CardRadius, collageUrls = item.collageUrls) {
                if (item.isWatched) WatchedTick(Modifier.align(Alignment.TopEnd).padding(6.dp))
                item.progressFraction?.let { Filament(it, Modifier.align(Alignment.BottomStart)) }
            }
        }
        caption?.let { CardCaption(it) }
    }
}

@Composable
private fun CardCaption(caption: TvCaption) {
    Column(Modifier.padding(top = 9.dp).height(CaptionHeight)) {
        Text(caption.title, style = TvText.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(caption.detail.orEmpty(), style = TvText.detail, color = ArclightTheme.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun TvPersonCard(name: String, imageUrl: String?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Column(Modifier.width(75.dp), Arrangement.spacedBy(7.dp), Alignment.CenterHorizontally) {
        TvPressable(onOpen, ArclightRadius.pill, modifier.size(52.dp), focusedContainer = Color.Transparent) { _ ->
            Artwork(imageUrl, name, Modifier.fillMaxSize(), radius = 26.dp)
        }
        Text(name, style = ArclightTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

internal val MediaItem.key: String get() = "${sourceId.value}/${id.value}"
