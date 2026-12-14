package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.ServerSection
import studio.gooofy.arclight.features.library.presentation.episodeLabel
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.progressFraction
import studio.gooofy.arclight.features.library.presentation.qualityBadge
import studio.gooofy.arclight.features.library.presentation.resumeLabel
import studio.gooofy.arclight.features.library.presentation.timeLeftLabel
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.MediaRow
import studio.gooofy.arclight.ui.components.PlayButton
import studio.gooofy.arclight.ui.components.PosterCard
import studio.gooofy.arclight.ui.components.ProgressBar
import studio.gooofy.arclight.ui.components.SectionHeader
import studio.gooofy.arclight.ui.components.WIDE_RATIO
import studio.gooofy.arclight.ui.components.Wordmark
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val HERO_WIDE_RATIO = 21f / 9f
private val LibraryCardWidth = 260.dp
private val PosterWidth = 132.dp
private val NextUpThumbWidth = 136.dp
private val ResumeCardMinWidth = 170.dp
private val WideHeroMinWidth = 600.dp
private val ArtShade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    greeting: String,
    showsMediaBadges: Boolean,
    onOpenLibrary: (Library) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onPlayItem: (MediaItem) -> Unit,
    contentPadding: PaddingValues,
    showsWordmark: Boolean,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        if (showsWordmark) item { Wordmark(Modifier.padding(start = ArclightSpace.xl, top = ArclightSpace.xs)) }
        item { Greeting(greeting, state.servers.size) }
        if (state.continueWatching.isNotEmpty()) item { ContinueWatching(state.continueWatching, onPlayItem) }
        if (state.nextUp.isNotEmpty()) item { NextUp(state.nextUp, onPlayItem) }
        if (state.recentlyAdded.isNotEmpty()) item { RecentlyAdded(state.recentlyAdded, showsMediaBadges, onOpenItem) }
        items(state.servers, key = { it.sourceId.value }) { server -> ServerShelf(server, onOpenLibrary) }
    }
}

@Composable
private fun Greeting(greeting: String, serverCount: Int) {
    Column(Modifier.padding(start = ArclightSpace.xl, end = ArclightSpace.xl, top = ArclightSpace.l)) {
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
private fun ContinueWatching(items: List<MediaItem>, onPlayItem: (MediaItem) -> Unit) {
    BoxWithConstraints(Modifier.padding(start = ArclightSpace.l, end = ArclightSpace.l, top = ArclightSpace.xxl)) {
        val isWide = maxWidth >= WideHeroMinWidth
        val columns = maxOf(2, (maxWidth / ResumeCardMinWidth).toInt().coerceAtMost(items.size - 1))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ResumeHero(items.first(), if (isWide) HERO_WIDE_RATIO else WIDE_RATIO) { onPlayItem(items.first()) }
            items.drop(1).chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { item -> ResumeCard(item, Modifier.weight(1f)) { onPlayItem(item) } }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ResumeHero(item: MediaItem, ratio: Float, onClick: () -> Unit) {
    Artwork(item.thumbUrl, item.headline, Modifier.fillMaxWidth().aspectRatio(ratio), radius = ArclightRadius.xl, onClick = onClick) {
        Box(Modifier.fillMaxSize().background(ArtShade))
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(ArclightSpace.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(item.headline, style = ArclightTheme.typography.title, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                item.resumeLabel?.let { Text(it, style = ArclightTheme.typography.secondary, color = Color.White.copy(alpha = 0.85f), maxLines = 2) }
            }
            PlayButton(onClick, size = 64.dp, progress = item.progressFraction ?: 0f, isProminent = true)
        }
    }
}

@Composable
private fun ResumeCard(item: MediaItem, modifier: Modifier, onClick: () -> Unit) {
    Artwork(item.thumbUrl, item.headline, modifier.aspectRatio(WIDE_RATIO), radius = ArclightRadius.l, onClick = onClick) {
        Box(Modifier.fillMaxSize().background(ArtShade))
        Column(Modifier.align(Alignment.BottomStart).padding(start = ArclightSpace.s, end = ArclightSpace.s, bottom = ArclightSpace.s)) {
            Text(item.headline, style = ArclightTheme.typography.bodyStrong, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            item.timeLeftLabel?.let { Text(it, style = ArclightTheme.typography.secondary, color = Color.White.copy(alpha = 0.85f), maxLines = 1) }
        }
        item.progressFraction?.let { ProgressBar(it, Modifier.align(Alignment.BottomStart)) }
    }
}

@Composable
private fun NextUp(items: List<MediaItem>, onPlayItem: (MediaItem) -> Unit) {
    Column(Modifier.padding(top = ArclightSpace.xxl), verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        SectionHeader("Next up")
        items.forEach { item ->
            MediaRow(
                title = item.headline,
                subtitle = item.episodeLabel,
                imageUrl = item.thumbUrl,
                imageWidth = NextUpThumbWidth,
                imageRatio = WIDE_RATIO,
                onClick = { onPlayItem(item) },
                modifier = Modifier.padding(horizontal = ArclightSpace.l),
                isCard = true,
            ) {
                PlayButton({ onPlayItem(item) }, Modifier.padding(end = ArclightSpace.xs))
            }
        }
    }
}

@Composable
private fun RecentlyAdded(items: List<MediaItem>, showsMediaBadges: Boolean, onOpenItem: (MediaItem) -> Unit) {
    Column(Modifier.padding(top = ArclightSpace.xxl)) {
        SectionHeader("Recently added")
        LazyRow(
            contentPadding = PaddingValues(start = ArclightSpace.l, end = ArclightSpace.l, top = ArclightSpace.s),
            horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        ) {
            items(items, key = { "${it.sourceId.value}/${it.id.value}" }) { item ->
                PosterCard(
                    title = item.headline,
                    imageUrl = item.posterUrl,
                    onClick = { onOpenItem(item) },
                    modifier = Modifier.width(PosterWidth),
                    subtitle = item.year?.toString(),
                    badge = item.qualityBadge.takeIf { showsMediaBadges },
                    isWatched = item.userData.played,
                )
            }
        }
    }
}

@Composable
private fun ServerShelf(server: ServerSection, onOpenLibrary: (Library) -> Unit) {
    Column(Modifier.padding(top = ArclightSpace.xxl)) {
        SectionHeader(server.name)
        server.error?.let {
            Text(it.userMessage, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.accent, modifier = Modifier.padding(horizontal = ArclightSpace.xl, vertical = ArclightSpace.xs))
        }
        LazyRow(
            contentPadding = PaddingValues(start = ArclightSpace.l, end = ArclightSpace.l, top = ArclightSpace.s, bottom = ArclightSpace.xl),
            horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        ) {
            items(server.libraries, key = { it.id.value }) { library -> LibraryCard(library) { onOpenLibrary(library) } }
        }
    }
}

@Composable
private fun LibraryCard(library: Library, onClick: () -> Unit) {
    Artwork(
        library.imageUrl,
        library.name,
        Modifier.width(LibraryCardWidth).aspectRatio(WIDE_RATIO),
        radius = ArclightRadius.l,
        onClick = onClick,
    ) {
        Box(Modifier.fillMaxSize().background(ArtShade))
        Text(
            library.name,
            style = ArclightTheme.typography.bodyStrong,
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomStart).padding(ArclightSpace.s),
        )
    }
}
