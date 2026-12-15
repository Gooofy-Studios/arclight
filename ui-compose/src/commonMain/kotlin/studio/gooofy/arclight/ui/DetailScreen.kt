package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.player.TrackChoices
import studio.gooofy.arclight.features.library.presentation.DetailAction
import studio.gooofy.arclight.features.library.presentation.DetailState
import studio.gooofy.arclight.features.library.presentation.DetailViewModel
import studio.gooofy.arclight.features.library.presentation.audioLabel
import studio.gooofy.arclight.features.library.presentation.badges
import studio.gooofy.arclight.features.library.presentation.collectionLabel
import studio.gooofy.arclight.features.library.presentation.detailFacts
import studio.gooofy.arclight.features.library.presentation.episodeHeading
import studio.gooofy.arclight.features.library.presentation.extraLabel
import studio.gooofy.arclight.features.library.presentation.seasonExtrasTitle
import studio.gooofy.arclight.features.library.presentation.playLabel
import studio.gooofy.arclight.features.library.presentation.subtitleLabel
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.EpisodeRow
import studio.gooofy.arclight.ui.components.FilterChips
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.MenuOption
import studio.gooofy.arclight.ui.components.OptionMenu
import studio.gooofy.arclight.ui.components.WIDE_RATIO
import studio.gooofy.arclight.ui.theme.ArclightControl
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val DetailMaxWidth = 640.dp
private val PosterWidth = 176.dp
private val BackdropHeight = 470.dp
private val HeaderClearance = 64.dp
private val CastSize = 72.dp
private val ExtraWidth = 220.dp
private const val BACKDROP_ALPHA = 0.7f
private const val SUBTITLE_OFF = -1

@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onOpenMediaInfo: (VersionId?) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        BlurredBackdrop(state.item?.let { it.backdropUrl ?: it.thumbUrl })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            state.item?.let { item ->
                DetailBody(item, state, viewModel::onAction, onPlay, onOpenItem, onOpenMediaInfo)
            } ?: state.error?.let { error ->
                Text(error.userMessage, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted, modifier = Modifier.padding(top = 120.dp))
            }
        }
        CircleButton(
            ArclightIcons.ArrowBack,
            "Back",
            onBack,
            Modifier.padding(top = contentPadding.calculateTopPadding()).padding(horizontal = ArclightSpace.l),
        )
    }
}

@Composable
private fun DetailBody(
    item: MediaItem,
    state: DetailState,
    onAction: (DetailAction) -> Unit,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onOpenMediaInfo: (VersionId?) -> Unit,
) {
    Column(
        Modifier.widthIn(max = DetailMaxWidth).fillMaxWidth().padding(horizontal = ArclightSpace.l).padding(top = HeaderClearance, bottom = ArclightSpace.xxl),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
    ) {
        DetailHeader(item, state.badges)
        PlayActions(state, onAction, onPlay) { onOpenMediaInfo(state.tracks?.selection?.versionId) }
        state.collections.firstOrNull()?.let { collection ->
            ListCard { ListRow(state.collectionLabel.orEmpty(), icon = ArclightIcons.Lib, onClick = { onOpenItem(collection) }) }
        }
        item.overview?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = ArclightTheme.typography.body, maxLines = 5, overflow = TextOverflow.Ellipsis)
        }
        state.tracks?.let { TrackRows(it, state, onAction) }
        if (item.type == MediaItemType.Series) SeasonEpisodes(state, onAction, onOpenItem)
        if (state.seasonExtras.isNotEmpty()) ExtrasRow(state.seasonExtras, state.seasonExtrasTitle) { onPlay(it, state.extraStart) }
        if (item.details.cast.isNotEmpty()) CastRow(item.details.cast)
        if (state.extrasRow.isNotEmpty()) ExtrasRow(state.extrasRow) { onPlay(it, state.extraStart) }
    }
}

@Composable
private fun DetailHeader(item: MediaItem, badges: List<String>) {
    val isWide = item.type == MediaItemType.Series || item.type == MediaItemType.Episode
    val alignment = if (isWide) Alignment.Start else Alignment.CenterHorizontally
    Column(Modifier.fillMaxWidth(), horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        if (isWide) {
            Artwork(item.thumbUrl ?: item.backdropUrl, item.title, Modifier.fillMaxWidth().aspectRatio(WIDE_RATIO), radius = ArclightRadius.xl) {
                if (item.type == MediaItemType.Series) ArtTitle(item.title, Modifier.align(Alignment.BottomStart))
            }
        } else {
            Artwork(item.posterUrl, item.title, Modifier.width(PosterWidth).aspectRatio(2f / 3f), radius = ArclightRadius.l)
        }
        item.episodeHeading?.let { Text(it, style = ArclightTheme.typography.bodyStrong, color = ArclightTheme.colors.accent) }
        if (item.type != MediaItemType.Series) {
            Text(item.title, style = ArclightTheme.typography.largeTitle, textAlign = if (isWide) TextAlign.Start else TextAlign.Center)
        }
        Facts(item.detailFacts)
        if (badges.isNotEmpty()) Pills(badges)
    }
}

@Composable
private fun ArtTitle(title: String, modifier: Modifier) {
    Text(
        title,
        style = ArclightTheme.typography.title.copy(shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 16f)),
        color = Color.White,
        modifier = modifier.padding(ArclightSpace.l),
    )
}

@Composable
private fun Facts(facts: List<String>) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        facts.forEach { Text(it, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted, maxLines = 1) }
    }
}

@Composable
private fun Pills(labels: List<String>) {
    val colors = ArclightTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { index, label ->
            val isFilled = index == 0
            Text(
                label,
                style = ArclightTheme.typography.caption,
                color = if (isFilled) colors.onAccent else colors.accent,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isFilled) colors.accent else Color.Transparent)
                    .border(1.5.dp, colors.accent, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun PlayActions(
    state: DetailState,
    onAction: (DetailAction) -> Unit,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpenMediaInfo: () -> Unit,
) {
    val target = state.playTarget
    val isWatched = state.item?.userData?.played == true
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
        val label = state.playLabel
        if (target != null && label != null) {
            PlayButton(label.title, label.detail) { onPlay(target, state.start()) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xxl)) {
            state.trailer?.let { trailer ->
                ActionButton(ArclightIcons.Film, "Trailer") { onPlay(trailer, state.extraStart) }
            }
            if (state.canRestart && target != null) {
                ActionButton(ArclightIcons.Restart, "Restart") { onPlay(target, state.start(fromBeginning = true)) }
            }
            ActionButton(
                if (isWatched) ArclightIcons.CheckCircle else ArclightIcons.Check,
                if (isWatched) "Watched" else "Mark watched",
                isOn = isWatched,
            ) { onAction(DetailAction.ToggleWatched) }
            if (state.item?.isPlayable == true) ActionButton(ArclightIcons.Info, "Media info", onClick = onOpenMediaInfo)
        }
    }
}

@Composable
private fun PlayButton(title: String, detail: String?, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .height(ArclightControl.button)
            .clip(CircleShape)
            .background(colors.accent)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ArclightIcons.Play, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(18.dp))
        Text(title, style = ArclightTheme.typography.button, color = colors.onAccent)
        detail?.let { Text(it, style = ArclightTheme.typography.body, color = colors.onAccent, modifier = Modifier.alpha(0.72f)) }
    }
}

@Composable
private fun ActionButton(icon: ImageVector, title: String, isOn: Boolean = false, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Column(
        Modifier.widthIn(min = 72.dp).clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            Modifier.size(52.dp).clip(CircleShape).background(if (isOn) colors.accent else colors.surface).border(1.dp, colors.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = if (isOn) colors.onAccent else colors.text, modifier = Modifier.size(22.dp))
        }
        Text(title, style = ArclightTheme.typography.secondary, color = colors.muted)
    }
}

@Composable
private fun TrackRows(tracks: TrackChoices, state: DetailState, onAction: (DetailAction) -> Unit) {
    ListCard {
        if (tracks.versions.size > 1) {
            TrackMenu(
                "Version",
                tracks.selectedVersion?.label.orEmpty(),
                tracks.versions.map { MenuOption(it.id, it.label) },
                tracks.selection.versionId,
            ) { onAction(DetailAction.SelectVersion(it)) }
            ListDivider()
        }
        TrackMenu(
            "Audio",
            state.audioLabel,
            tracks.audioTracks.map { MenuOption<Int?>(it.streamIndex, it.label, it.isPlayable) },
            tracks.selection.audioStreamIndex,
        ) { index -> index?.let { onAction(DetailAction.SelectAudio(it)) } }
        ListDivider()
        TrackMenu(
            "Subtitles",
            state.subtitleLabel,
            listOf(MenuOption(SUBTITLE_OFF, "Off")) + tracks.subtitles.map { MenuOption(it.streamIndex, it.label) },
            tracks.selection.subtitleStreamIndex ?: SUBTITLE_OFF,
        ) { index -> onAction(DetailAction.SelectSubtitle(index.takeIf { it != SUBTITLE_OFF })) }
    }
}

@Composable
private fun <T> TrackMenu(title: String, value: String, options: List<MenuOption<T>>, selection: T, onSelect: (T) -> Unit) {
    val colors = ArclightTheme.colors
    OptionMenu(options, selection, onSelect) { open ->
        Row(
            Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = ArclightSpace.l, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = ArclightTheme.typography.body, color = colors.muted, modifier = Modifier.width(80.dp))
            Text(value, style = ArclightTheme.typography.bodyStrong, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(ArclightIcons.Chev, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SeasonEpisodes(state: DetailState, onAction: (DetailAction) -> Unit, onOpenItem: (MediaItem) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        if (state.seasons.size > 1) {
            FilterChips(
                options = state.seasons.map { it.id to it.title },
                selected = state.seasonId,
                onSelect = { id -> id?.let { onAction(DetailAction.SelectSeason(it)) } },
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            )
        }
        state.episodes.forEach { episode ->
            EpisodeRow(episode, onClick = { onOpenItem(episode) }, isCurrent = episode.id == state.playTarget?.id)
        }
    }
}

@Composable
private fun CastRow(cast: List<Person>) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        Text("Cast", style = ArclightTheme.typography.section)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.m)) {
            items(cast) { person -> CastMember(person) }
        }
    }
}

@Composable
private fun CastMember(person: Person) {
    Column(Modifier.width(80.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Artwork(person.imageUrl, person.name, Modifier.size(CastSize), radius = CastSize / 2)
        Text(person.name, style = ArclightTheme.typography.caption, textAlign = TextAlign.Center, maxLines = 2)
        person.role?.let {
            Text(it, style = ArclightTheme.typography.caption, color = ArclightTheme.colors.muted, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
private fun ExtrasRow(extras: List<MediaItem>, title: String = "Extras", onPlay: (MediaItem) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        Text(title, style = ArclightTheme.typography.section)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.m)) {
            items(extras, key = { it.id.value }) { extra -> ExtraCard(extra) { onPlay(extra) } }
        }
    }
}

@Composable
private fun ExtraCard(extra: MediaItem, onClick: () -> Unit) {
    Column(Modifier.width(ExtraWidth).clickable(role = Role.Button, onClick = onClick), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Artwork(extra.thumbUrl ?: extra.posterUrl, extra.title, Modifier.size(ExtraWidth, ExtraWidth / WIDE_RATIO), radius = 15.dp)
        Text(extra.title, style = ArclightTheme.typography.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
        extra.extraLabel?.let { Text(it, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.muted) }
    }
}

@Composable
private fun BlurredBackdrop(imageUrl: String?) {
    val bg = ArclightTheme.colors.bg
    Box(Modifier.fillMaxWidth().height(BackdropHeight)) {
        AsyncImage(
            imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(28.dp).alpha(BACKDROP_ALPHA),
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(bg.copy(alpha = 0.2f), bg))))
    }
}
