package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

const val POSTER_RATIO = 2f / 3f
const val WIDE_RATIO = 16f / 9f
private val BadgeScrim = Color.Black.copy(alpha = 0.6f)
private val BadgeText = Color(0xFFF6DCAE)

@Composable
fun PosterCard(
    title: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    aspectRatio: Float = POSTER_RATIO,
    badge: String? = null,
    isWatched: Boolean = false,
    progress: Float? = null,
    collageUrls: List<String> = emptyList(),
) {
    Column(modifier.clickable(onClick = onClick)) {
        Artwork(imageUrl, title, Modifier.fillMaxWidth().aspectRatio(aspectRatio), ArclightRadius.m, collageUrls = collageUrls) {
            badge?.let { Badge(it, Modifier.align(Alignment.TopStart).padding(ArclightSpace.xs)) }
            if (isWatched) WatchedTick(Modifier.align(Alignment.TopEnd).padding(7.dp))
            progress?.let { ProgressBar(it, Modifier.align(Alignment.BottomStart)) }
        }
        Spacer(Modifier.height(9.dp))
        Text(title, style = ArclightTheme.typography.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
        subtitle?.let { Text(it, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.muted, maxLines = 1) }
    }
}

@Composable
fun Artwork(
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    radius: Dp = ArclightRadius.m,
    onClick: (() -> Unit)? = null,
    collageUrls: List<String> = emptyList(),
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .shadow(10.dp, shape, spotColor = ArclightTheme.colors.shadow)
            .clip(shape)
            .background(ArclightTheme.colors.raised)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        if (imageUrl == null && collageUrls.isNotEmpty()) {
            PosterCollage(collageUrls, contentDescription)
        } else {
            AsyncImage(imageUrl, contentDescription, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        overlay()
    }
}

@Composable
private fun PosterCollage(urls: List<String>, contentDescription: String?) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        collageRows(urls).forEach { row ->
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                row.forEach { url ->
                    AsyncImage(url, contentDescription, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

private fun collageRows(urls: List<String>): List<List<String>> = if (urls.size == 4) urls.chunked(2) else listOf(urls)

@Composable
fun WatchedTick(modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    Box(modifier.size(22.dp).background(colors.accent, CircleShape), contentAlignment = Alignment.Center) {
        Icon(ArclightIcons.Check, contentDescription = "Watched", tint = colors.onAccent, modifier = Modifier.size(13.dp))
    }
}

@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(3.dp).background(ArclightTheme.colors.accent))
}

@Composable
private fun Badge(text: String, modifier: Modifier) {
    Text(
        text,
        style = ArclightTheme.typography.caption,
        color = BadgeText,
        modifier = modifier.background(BadgeScrim, CircleShape).padding(horizontal = ArclightSpace.xs, vertical = 3.dp),
    )
}
