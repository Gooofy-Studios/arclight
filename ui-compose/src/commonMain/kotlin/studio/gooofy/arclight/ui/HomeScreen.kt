package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.domain.LibraryGroup
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.HomeSection
import studio.gooofy.arclight.features.library.presentation.ServerSection
import studio.gooofy.arclight.features.library.presentation.episodeLabel
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.progressFraction
import studio.gooofy.arclight.features.library.presentation.qualityBadge
import studio.gooofy.arclight.features.library.presentation.resumeLabel
import studio.gooofy.arclight.features.library.presentation.timeLeftLabel
import studio.gooofy.arclight.features.profiles.presentation.ProfileTile
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.MediaRow
import studio.gooofy.arclight.ui.components.PageDots
import studio.gooofy.arclight.ui.components.PlayButton
import studio.gooofy.arclight.ui.components.PosterCard
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.components.ProgressBar
import studio.gooofy.arclight.ui.components.SectionHeader
import studio.gooofy.arclight.ui.components.WIDE_RATIO
import studio.gooofy.arclight.ui.components.Wordmark
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val HERO_WIDE_RATIO = 21f / 9f
private val LibraryCardWidth = 168.dp
private val PosterWidth = 132.dp
private val NextUpThumbWidth = 136.dp
private val ResumeSpacing = 14.dp
private const val RESUME_COLUMNS = 2
private const val WIDE_RESUME_COLUMNS = 4
private val WideHeroMinWidth = 600.dp
private val ArtShade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    greeting: String,
    showsMediaBadges: Boolean,
    onOpenLibrary: (LibraryGroup) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onPlayItem: (MediaItem) -> Unit,
    contentPadding: PaddingValues,
    showsWordmark: Boolean,
    profile: ProfileTile?,
    onProfiles: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        if (showsWordmark || profile != null) item { HomeHeader(showsWordmark, profile, onProfiles) }
        item { Greeting(greeting, state.servers.size) }
        val failedServers = state.servers.filter { it.error != null }
        items(state.sections) { section ->
            when (section) {
                is HomeSection.ContinueWatching -> ContinueWatching(section.items, onPlayItem)
                is HomeSection.NextUp -> NextUp(section.items, onPlayItem)
                is HomeSection.Libraries -> if (section.libraries.isNotEmpty() || failedServers.isNotEmpty()) {
                    MyLibrary(section.libraries, failedServers, onOpenLibrary)
                }
                is HomeSection.Items -> ItemsRow(section, showsMediaBadges, onOpenItem)
            }
        }
        item { Spacer(Modifier.height(ArclightSpace.xl)) }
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
            ProfileFace(it.initial, it.avatar, Modifier.clip(CircleShape).clickable(onClickLabel = "Switch profile", onClick = onProfiles), size = 38.dp)
        }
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
    BoxWithConstraints(Modifier.padding(top = ArclightSpace.xxl)) {
        val isWide = maxWidth >= WideHeroMinWidth
        val visibleColumns = if (isWide) WIDE_RESUME_COLUMNS else RESUME_COLUMNS
        val cards = items.drop(1)
        val rows = if (cards.size > visibleColumns) 2 else 1
        val pages = cards.chunked(rows).chunked(visibleColumns)
        val pagerState = rememberPagerState { pages.size }
        Column(verticalArrangement = Arrangement.spacedBy(ResumeSpacing), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(horizontal = ArclightSpace.l)) {
                ResumeHero(items.first(), if (isWide) HERO_WIDE_RATIO else WIDE_RATIO) { onPlayItem(items.first()) }
            }
            HorizontalPager(
                pagerState,
                contentPadding = PaddingValues(horizontal = ArclightSpace.l),
                pageSpacing = ResumeSpacing,
                verticalAlignment = Alignment.Top,
            ) { page ->
                ResumePage(pages[page], visibleColumns, onPlayItem)
            }
            if (pages.size > 1) PageDots(pages.size, pagerState.currentPage)
        }
    }
}

@Composable
private fun ResumePage(columns: List<List<MediaItem>>, visibleColumns: Int, onPlayItem: (MediaItem) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ResumeSpacing)) {
        repeat(visibleColumns) { index ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ResumeSpacing)) {
                columns.getOrNull(index)?.forEach { item -> ResumeCard(item, Modifier.fillMaxWidth()) { onPlayItem(item) } }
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
private fun ItemsRow(row: HomeSection.Items, showsMediaBadges: Boolean, onOpenItem: (MediaItem) -> Unit) {
    Column(Modifier.padding(top = ArclightSpace.xxl)) {
        SectionHeader(row.title)
        LazyRow(
            contentPadding = PaddingValues(start = ArclightSpace.l, end = ArclightSpace.l, top = ArclightSpace.s),
            horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        ) {
            items(row.items, key = { "${it.sourceId.value}/${it.id.value}" }) { item ->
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
private fun MyLibrary(libraries: List<LibraryGroup>, failedServers: List<ServerSection>, onOpenLibrary: (LibraryGroup) -> Unit) {
    Column(Modifier.padding(top = ArclightSpace.xxl)) {
        SectionHeader("My Library")
        failedServers.forEach { server ->
            Text(
                "${server.name}: ${server.error?.userMessage.orEmpty()}",
                style = ArclightTheme.typography.secondary,
                color = ArclightTheme.colors.accent,
                modifier = Modifier.padding(horizontal = ArclightSpace.xl, vertical = ArclightSpace.xs),
            )
        }
        LazyRow(
            contentPadding = PaddingValues(start = ArclightSpace.l, end = ArclightSpace.l, top = ArclightSpace.s),
            horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        ) {
            items(libraries, key = { it.name }) { library -> LibraryCard(library) { onOpenLibrary(library) } }
        }
    }
}

@Composable
private fun LibraryCard(library: LibraryGroup, onClick: () -> Unit) {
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
