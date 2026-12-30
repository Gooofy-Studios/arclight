package studio.gooofy.arclight.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.transformations
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.player.TrackChoices
import studio.gooofy.arclight.features.library.presentation.DetailAction
import studio.gooofy.arclight.features.library.presentation.DetailMoreEntry
import studio.gooofy.arclight.features.library.presentation.DetailState
import studio.gooofy.arclight.features.library.presentation.DetailViewModel
import studio.gooofy.arclight.features.library.presentation.ItemMenuEntry
import studio.gooofy.arclight.features.library.presentation.audioLabel
import studio.gooofy.arclight.features.library.presentation.audienceScoreLabel
import studio.gooofy.arclight.features.library.presentation.badges
import studio.gooofy.arclight.features.library.presentation.criticScoreLabel
import studio.gooofy.arclight.features.library.presentation.detailFacts
import studio.gooofy.arclight.features.library.presentation.detailLargePortraitUrl
import studio.gooofy.arclight.features.library.presentation.detailPortraitUrl
import studio.gooofy.arclight.features.library.presentation.episodeHeading
import studio.gooofy.arclight.features.library.presentation.extraLabel
import studio.gooofy.arclight.features.library.presentation.imdbRatingLabel
import studio.gooofy.arclight.features.library.presentation.isAudienceFresh
import studio.gooofy.arclight.features.library.presentation.isCriticFresh
import studio.gooofy.arclight.features.library.presentation.isWatched
import studio.gooofy.arclight.features.library.presentation.playLabel
import studio.gooofy.arclight.features.library.presentation.resumeFraction
import studio.gooofy.arclight.features.library.presentation.seasonExtrasTitle
import studio.gooofy.arclight.features.library.presentation.serverRatingLabel
import studio.gooofy.arclight.features.library.presentation.subtitleLabel
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.BackButtons
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.DenSheet
import studio.gooofy.arclight.ui.components.EpisodeRow
import studio.gooofy.arclight.ui.components.ErrorCard
import studio.gooofy.arclight.ui.components.FavoriteHeart
import studio.gooofy.arclight.ui.components.FilterChips
import studio.gooofy.arclight.ui.components.GoldPlayButton
import studio.gooofy.arclight.ui.components.ImdbMark
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.LocalAppearance
import studio.gooofy.arclight.ui.components.LocalReducesMotion
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.PanelOptionRow
import studio.gooofy.arclight.ui.components.PickerOption
import studio.gooofy.arclight.ui.components.PickerSheet
import studio.gooofy.arclight.ui.components.Pills
import studio.gooofy.arclight.ui.components.Rating
import studio.gooofy.arclight.ui.components.RingMark
import studio.gooofy.arclight.ui.components.RingPlay
import studio.gooofy.arclight.ui.components.SectionHeader
import studio.gooofy.arclight.ui.components.ServerRating
import studio.gooofy.arclight.ui.components.TabletInset
import studio.gooofy.arclight.ui.components.ToggleRow
import studio.gooofy.arclight.ui.components.PopcornMark
import studio.gooofy.arclight.ui.components.TomatoMark
import studio.gooofy.arclight.ui.components.WIDE_RATIO
import studio.gooofy.arclight.ui.theme.ArclightControl
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val DetailMaxWidth = 640.dp
private val CastSize = 72.dp
private val ExtraWidth = 220.dp
private val WideLogoHeight = 80.dp
private val TitleLogoHeight = 96.dp
private val LogoMaxWidth = 300.dp
private val LogoGracePeriod = 400.milliseconds
private val ActionMaxWidth = 88.dp
private val InlineActionSize = 50.dp

@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    showsMediaBadges: Boolean,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onOpenPerson: (Person) -> Unit,
    onOpenMediaInfo: (MediaItem, VersionId?) -> Unit,
    onOpenRemoteTrailer: (url: String, videoId: String?) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (LocalWindowLayout.current.isTablet) {
        TabletDetail(state, showsMediaBadges, viewModel::onAction, onPlay, onOpenItem, onOpenPerson, onOpenMediaInfo, onOpenRemoteTrailer, onBack, contentPadding)
    } else {
        PhoneDetail(state, showsMediaBadges, viewModel::onAction, onPlay, onOpenItem, onOpenPerson, onOpenMediaInfo, onOpenRemoteTrailer, onBack, contentPadding)
    }
}

@Composable
private fun PhoneDetail(
    state: DetailState,
    showsMediaBadges: Boolean,
    onAction: (DetailAction) -> Unit,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onOpenPerson: (Person) -> Unit,
    onOpenMediaInfo: (MediaItem, VersionId?) -> Unit,
    onOpenRemoteTrailer: (url: String, videoId: String?) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val appearance = LocalAppearance.current
    DetailHeroScroll(
        state.item?.title.orEmpty(),
        state.item?.detailPortraitUrl(appearance.episodesUseShowArt),
        state.item?.detailLargePortraitUrl(appearance.episodesUseShowArt),
        contentPadding,
        showsWholeImage = state.item?.type == MediaItemType.Episode && appearance.blursEpisodeBackdrops,
        buttons = {
            BackButtons(onBack)
            state.item?.takeIf { it.canBeFavorite }?.let { FavoriteButton(it) }
        },
    ) {
        state.item?.let { item ->
            DetailBody(item, state, showsMediaBadges, onAction, onPlay, onOpenItem, onOpenPerson, onOpenMediaInfo, onOpenRemoteTrailer)
        } ?: state.error?.let { error ->
            ErrorCard(error.userMessage)
        }
    }
}

private const val FAVORITE_FLASH_MILLIS = 450
private const val HEART_SHARE = 0.42f

@Composable
internal fun FavoriteButton(item: MediaItem, size: Dp = ArclightControl.iconButton) {
    val select = itemMenuSelector()
    val haptics = LocalHapticFeedback.current
    var pending by remember(item.sourceId, item.id, item.userData.isFavorite) { mutableStateOf<Boolean?>(null) }
    val isFavorite = pending ?: item.userData.isFavorite
    val flash = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val reducesMotion = LocalReducesMotion.current
    val label = if (isFavorite) "Remove from favorites" else "Add to favorites"
    CircleButton(
        onClick = {
            select(item, if (isFavorite) ItemMenuEntry.RemoveFromFavorites else ItemMenuEntry.AddToFavorites)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            if (!isFavorite && !reducesMotion) scope.launch { flash.snapTo(1f); flash.animateTo(0f, tween(FAVORITE_FLASH_MILLIS)) }
            pending = !isFavorite
        },
        modifier = Modifier.semantics { contentDescription = label },
        size = size,
    ) {
        FavoriteHeart(isFavorite, flash.value, Modifier.size(size * HEART_SHARE))
    }
}

@Composable
private fun DetailBody(
    item: MediaItem,
    state: DetailState,
    showsMediaBadges: Boolean,
    onAction: (DetailAction) -> Unit,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onOpenPerson: (Person) -> Unit,
    onOpenMediaInfo: (MediaItem, VersionId?) -> Unit,
    onOpenRemoteTrailer: (url: String, videoId: String?) -> Unit,
) {
    var sheet by remember { mutableStateOf<DetailSheet?>(null) }
    Column(
        Modifier.widthIn(max = DetailMaxWidth).fillMaxWidth().padding(horizontal = ArclightSpace.l).padding(bottom = ArclightSpace.xxl),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
    ) {
        DetailHeader(item, state)
        PlayActions(state, onPlay, onOpenRemoteTrailer, onOpenMore = { sheet = DetailSheet.More }) { state.versionOwner?.let { onOpenMediaInfo(it, state.tracks?.selection?.versionId) } }
        item.overview?.takeIf { it.isNotBlank() }?.let { Overview(it) }
        state.tracks?.let { TrackRows(it, state) { kind -> sheet = kind } }
        if (item.type == MediaItemType.Series) SeasonEpisodes(state, onAction, onOpenItem)
        if (state.seasonExtras.isNotEmpty()) ExtrasRow(state.seasonExtras, state.seasonExtrasTitle) { onPlay(it, state.extraStart) }
        if (item.details.cast.isNotEmpty()) CastRow(item.details.cast, onOpenPerson)
        if (state.extrasRow.isNotEmpty()) ExtrasRow(state.extrasRow) { onPlay(it, state.extraStart) }
        if (state.similar.isNotEmpty()) PosterRow("More like this", state.similar, showsMediaBadges, onOpenItem)
    }
    sheet?.let { DetailSheetHost(it, state, onAction, onOpenItem) { sheet = null } }
}

internal enum class DetailSheet { Version, Audio, Subtitles, More }

@Composable
internal fun DetailSheetHost(kind: DetailSheet, state: DetailState, onAction: (DetailAction) -> Unit, onOpenItem: (MediaItem) -> Unit, onClose: () -> Unit) {
    when (kind) {
        DetailSheet.More -> MoreSheet(state, onOpenItem, onClose)
        DetailSheet.Version -> state.tracks?.let { VersionSheet(state, it, onAction, onClose) }
        else -> state.tracks?.let { TrackSheet(kind, it, onAction, onClose) }
    }
}

@Composable
private fun DetailHeader(item: MediaItem, state: DetailState) {
    val isWide = item.type == MediaItemType.Series || item.type == MediaItemType.Episode
    val isLeading = item.type == MediaItemType.Episode
    val alignment = if (isLeading) Alignment.Start else Alignment.CenterHorizontally
    Column(Modifier.fillMaxWidth(), horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        item.episodeHeading?.let { Text(it, style = ArclightTheme.typography.bodyStrong, color = ArclightTheme.colors.accent) }
        val logo = item.logoUrl.takeIf { item.type != MediaItemType.Episode }
        if (logo != null) {
            Logo(logo, item.title, if (isWide) WideLogoHeight else TitleLogoHeight, Modifier.padding(vertical = ArclightSpace.xs), Alignment.Center)
        } else {
            Text(item.title, style = ArclightTheme.typography.largeTitle, textAlign = if (isLeading) TextAlign.Start else TextAlign.Center)
        }
        Facts(item, state, alignment)
        if (state.badges.isNotEmpty()) Pills(state.badges)
    }
}

@Composable
fun Logo(
    url: String,
    title: String,
    maxHeight: Dp,
    modifier: Modifier,
    alignment: Alignment,
    maxWidth: Dp = LogoMaxWidth,
    titleStyle: TextStyle = ArclightTheme.typography.largeTitle,
    background: Color = ArclightTheme.colors.bg,
) {
    val context = LocalPlatformContext.current
    val request = remember(url, background) { ImageRequest.Builder(context).data(url).transformations(LogoContrastTransformation(background)).build() }
    var isLoaded by remember(url) { mutableStateOf(false) }
    var isSlow by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) {
        delay(LogoGracePeriod)
        isSlow = true
    }
    Box(modifier.widthIn(max = maxWidth), contentAlignment = alignment) {
        AsyncImage(
            request,
            contentDescription = title,
            contentScale = ContentScale.Fit,
            alignment = alignment,
            onSuccess = { isLoaded = true },
            modifier = Modifier.heightIn(max = maxHeight),
        )
        if (isSlow && !isLoaded) {
            Text(title, Modifier.clearAndSetSemantics {}, style = titleStyle, textAlign = if (alignment == Alignment.Center) TextAlign.Center else TextAlign.Start, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun Facts(item: MediaItem, state: DetailState, alignment: Alignment.Horizontal = Alignment.CenterHorizontally) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp, alignment), verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs), itemVerticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            item.detailFacts.forEach { FactText(it) }
        }
        Ratings(state)
    }
}

@Composable
private fun Ratings(state: DetailState) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        state.imdbRatingLabel?.let { Rating("IMDb", it, spacing = 6.dp) { ImdbMark() } }
        state.serverRatingLabel?.let { ServerRating(it) }
        state.criticScoreLabel?.let { Rating("Rotten Tomatoes", it) { TomatoMark(state.isCriticFresh) } }
        state.audienceScoreLabel?.let { Rating("Rotten Tomatoes audience", it) { PopcornMark(state.isAudienceFresh) } }
    }
}

@Composable
private fun FactText(text: String) {
    Text(text, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted, maxLines = 1)
}

@Composable
internal fun PlayActions(
    state: DetailState,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpenRemoteTrailer: (url: String, videoId: String?) -> Unit,
    onOpenMore: () -> Unit,
    modifier: Modifier = Modifier,
    isInline: Boolean = false,
    onOpenMediaInfo: () -> Unit,
) {
    val target = state.playTarget
    val label = state.playLabel
    val playButton: @Composable () -> Unit = {
        if (target != null && label != null) {
            GoldPlayButton(label.title, label.detail, target.resumeFraction, fillsWidth = !isInline) { onPlay(target, state.start()) }
        }
    }
    val actions: @Composable RowScope.() -> Unit = { ActionButtons(state, onPlay, onOpenRemoteTrailer, onOpenMore, onOpenMediaInfo, showsTitles = !isInline) }
    if (isInline) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s), verticalAlignment = Alignment.CenterVertically) {
            playButton()
            actions()
        }
    } else {
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
            playButton()
            Row(content = actions)
        }
    }
}

@Composable
private fun RowScope.ActionButtons(
    state: DetailState,
    onPlay: (MediaItem, PlaybackStart) -> Unit,
    onOpenRemoteTrailer: (url: String, videoId: String?) -> Unit,
    onOpenMore: () -> Unit,
    onOpenMediaInfo: () -> Unit,
    showsTitles: Boolean,
) {
    val target = state.playTarget
    val item = state.item
    val isWatched = item?.isWatched == true
    val select = itemMenuSelector()
    if (state.canRestart && target != null) {
        ActionButton(ArclightIcons.Restart, "Restart", showsTitles) { onPlay(target, state.start(fromBeginning = true)) }
    }
    val trailer = state.trailer
    val remoteTrailer = state.remoteTrailerUrl
    when {
        trailer != null -> ActionButton(ArclightIcons.Film, "Trailer", showsTitles) { onPlay(trailer, state.extraStart) }
        remoteTrailer != null -> ActionButton(ArclightIcons.Film, "Trailer", showsTitles) { onOpenRemoteTrailer(remoteTrailer, state.remoteTrailerVideoId) }
    }
    item?.let {
        ActionButton(ArclightIcons.CheckCircle, if (isWatched) "Watched" else "Mark watched", showsTitles, isOn = isWatched, isRing = true) {
            select(it, if (isWatched) ItemMenuEntry.MarkUnwatched else ItemMenuEntry.MarkWatched)
        }
    }
    if (item?.isPlayable == true) ActionButton(ArclightIcons.Info, "Media info", showsTitles, onClick = onOpenMediaInfo)
    if (!showsTitles) item?.takeIf { it.canBeFavorite }?.let { FavoriteButton(it, size = InlineActionSize) }
    if (state.moreEntries.isNotEmpty()) ActionButton(ArclightIcons.More, "More", showsTitles, onClick = onOpenMore)
}

@Composable
private fun RowScope.ActionButton(icon: ImageVector, title: String, showsTitle: Boolean, isOn: Boolean = false, isRing: Boolean = false, onClick: () -> Unit) {
    if (!showsTitle) {
        ActionCircle(
            icon,
            isOn,
            isRing,
            InlineActionSize,
            ArclightTheme.colors.glass,
            Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = title },
        )
        return
    }
    Column(
        Modifier.weight(1f, fill = false).width(ActionMaxWidth).clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        ActionCircle(icon, isOn, isRing, 52.dp, ArclightTheme.colors.surface)
        ActionTitle(title)
    }
}

@Composable
private fun ActionTitle(title: String) {
    val style = ArclightTheme.typography.secondary
    Text(
        title,
        Modifier.padding(horizontal = 2.dp),
        style = style,
        color = ArclightTheme.colors.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * 0.8f, maxFontSize = style.fontSize),
    )
}

@Composable
private fun ActionCircle(icon: ImageVector, isOn: Boolean, isRing: Boolean, size: Dp, container: Color, modifier: Modifier = Modifier) {
    if (isRing) return RingPlay(modifier.size(size), progress = if (isOn) 1f else 0f, mark = if (isOn) RingMark.Check else RingMark.FaintCheck)
    val colors = ArclightTheme.colors
    Box(
        modifier.size(size).clip(CircleShape).background(if (isOn) colors.accent else container).border(1.dp, colors.line, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (isOn) colors.onAccent else colors.text, modifier = Modifier.size(22.dp))
    }
}

@Composable
internal fun TrackRows(tracks: TrackChoices, state: DetailState, modifier: Modifier = Modifier, onOpen: (DetailSheet) -> Unit) {
    ListCard(modifier) {
        if (tracks.versions.size > 1) {
            TrackRow("Version", tracks.selectedVersion?.label.orEmpty()) { onOpen(DetailSheet.Version) }
            ListDivider()
        }
        TrackRow("Audio", state.audioLabel) { onOpen(DetailSheet.Audio) }
        ListDivider()
        TrackRow("Subtitles", state.subtitleLabel) { onOpen(DetailSheet.Subtitles) }
    }
}

@Composable
private fun TrackRow(title: String, value: String, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = ArclightSpace.l, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = ArclightTheme.typography.body, color = colors.muted, modifier = Modifier.width(80.dp))
        Text(value, style = ArclightTheme.typography.bodyStrong, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Icon(ArclightIcons.Chev, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun VersionSheet(state: DetailState, tracks: TrackChoices, onAction: (DetailAction) -> Unit, onClose: () -> Unit) {
    DenSheet("Choose a version", onClose, state.versionNote) {
        Column {
            tracks.versions.forEach { option ->
                PanelOptionRow(
                    option.label,
                    option == tracks.selectedVersion,
                    onClick = {
                        onAction(DetailAction.SelectVersion(option))
                        onClose()
                    },
                    subtitle = option.detail.ifEmpty { null },
                    tag = "Best here".takeIf { option.isBest },
                    inset = 0.dp,
                )
            }
        }
        ListCard {
            ToggleRow(state.remembersVersionLabel, tracks.isRemembered, { onAction(DetailAction.SetRemembersVersion(it)) }, icon = ArclightIcons.CheckCircle)
        }
    }
}

@Composable
private fun TrackSheet(kind: DetailSheet, tracks: TrackChoices, onAction: (DetailAction) -> Unit, onClose: () -> Unit) {
    val send = { action: DetailAction ->
        onAction(action)
        onClose()
    }
    val selection = tracks.selection
    when (kind) {
        DetailSheet.Audio -> PickerSheet(
            "Audio",
            tracks.audioTracks.map {
                PickerOption(it.label, it.streamIndex == selection.audioStreamIndex, subtitle = "Can't play on this device".takeUnless { _ -> it.isPlayable }, isEnabled = it.isPlayable)
            },
            onClose,
        ) { send(DetailAction.SelectAudio(tracks.audioTracks[it].streamIndex)) }
        else -> PickerSheet(
            "Subtitles",
            listOf(PickerOption("Off", selection.subtitleStreamIndex == null)) + tracks.subtitles.map { PickerOption(it.label, it.streamIndex == selection.subtitleStreamIndex) },
            onClose,
        ) { index -> send(DetailAction.SelectSubtitle(tracks.subtitles.getOrNull(index - 1)?.streamIndex)) }
    }
}

@Composable
private fun MoreSheet(state: DetailState, onOpenItem: (MediaItem) -> Unit, onClose: () -> Unit) {
    val select = itemMenuSelector()
    val entries = state.moreEntries
    PickerSheet(
        state.item?.title.orEmpty(),
        entries.map { PickerOption(it.label, isSelected = false, icon = it.icon) },
        onClose,
    ) { index ->
        onClose()
        when (val entry = entries[index]) {
            DetailMoreEntry.AddToCollection -> state.item?.let { select(it, ItemMenuEntry.AddToCollection) }
            DetailMoreEntry.ChangeArtwork -> state.item?.let { select(it, ItemMenuEntry.ChangeArtwork) }
            is DetailMoreEntry.Open -> onOpenItem(entry.item)
        }
    }
}

private val DetailMoreEntry.icon: ImageVector
    get() = when (this) {
        DetailMoreEntry.AddToCollection -> ArclightIcons.Plus
        DetailMoreEntry.ChangeArtwork -> ArclightIcons.Pencil
        is DetailMoreEntry.Open -> ArclightIcons.Lib
    }

@Composable
private fun SeasonEpisodes(state: DetailState, onAction: (DetailAction) -> Unit, onOpenItem: (MediaItem) -> Unit) {
    val seasonIndex = state.seasons.indexOfFirst { it.id == state.seasonId }
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        if (state.seasons.size > 1) {
            FilterChips(
                options = state.seasons.map { it.id to it.title },
                selected = state.seasonId,
                onSelect = { id -> id?.let { onAction(DetailAction.SelectSeason(it)) } },
                modifier = Modifier.bleedsHorizontally(ArclightSpace.l).horizontalScroll(rememberScrollState()).padding(horizontal = ArclightSpace.l),
            )
        }
        state.episodesError?.let { ErrorCard(it.userMessage, onRetry = { onAction(DetailAction.Refresh) }) }
        AnimatedContent(
            targetState = seasonIndex to state.episodes,
            contentKey = { it.first },
            transitionSpec = { slideBetweenSeasons(forward = targetState.first > initialState.first) },
        ) { (_, episodes) ->
            Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
                episodes.forEach { episode ->
                    EpisodeRow(
                        episode,
                        onClick = { onOpenItem(episode) },
                        isCurrent = episode.id == state.playTarget?.id,
                        onLongClick = itemMenuOpener(episode),
                    )
                }
            }
        }
    }
}

private fun slideBetweenSeasons(forward: Boolean): ContentTransform {
    val direction = if (forward) 1 else -1
    return (slideInHorizontally { it * direction } + fadeIn()) togetherWith (slideOutHorizontally { -it * direction } + fadeOut())
}

@Composable
internal fun CastRow(cast: List<Person>, onOpenPerson: (Person) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        SectionHeader("Cast", inset = 0.dp)
        BleedingRow {
            items(cast) { person -> CastMember(person) { onOpenPerson(person) } }
        }
    }
}

@Composable
private fun BleedingRow(content: LazyListScope.() -> Unit) {
    val inset = if (LocalWindowLayout.current.isTablet) TabletInset else ArclightSpace.l
    LazyRow(
        Modifier.bleedsHorizontally(inset),
        contentPadding = PaddingValues(horizontal = inset),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.m),
        content = content,
    )
}

@Composable
internal fun CastMember(person: Person, onClick: () -> Unit) {
    Column(Modifier.width(80.dp).clickable(role = Role.Button, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Artwork(person.imageUrl, person.name, Modifier.size(CastSize), radius = CastSize / 2)
        Text(person.name, style = ArclightTheme.typography.caption, textAlign = TextAlign.Center, maxLines = 2)
        person.role?.let {
            Text(it, style = ArclightTheme.typography.caption, color = ArclightTheme.colors.muted, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
internal fun ExtrasRow(extras: List<MediaItem>, title: String = "Extras", onPlay: (MediaItem) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        SectionHeader(title, inset = 0.dp)
        BleedingRow {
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
