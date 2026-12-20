package studio.gooofy.arclight.android.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.playerSubtitle
import studio.gooofy.arclight.features.playback.domain.Trickplay
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.TransferRate
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val Scrim = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.65f),
    0.32f to Color.Transparent,
    0.52f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.85f),
)
private val TrackBackground = Color.White.copy(alpha = 0.22f)
private val BufferedTrack = Color.White.copy(alpha = 0.42f)
private val TrackHeight = 5.dp
private val ThumbSize = 15.dp
private val EdgeInset = 16.dp

class PlayerControlActions(
    val close: () -> Unit,
    val interact: () -> Unit,
    val openPanel: (PlayerPanelKind) -> Unit,
    val showChapters: (Boolean) -> Unit,
    val lock: () -> Unit,
    val rotate: (() -> Unit)?,
    val cycleFit: () -> Unit,
    val pictureInPicture: () -> Unit,
    val cast: () -> Unit,
    val skip: (Double) -> Unit,
)

@Composable
fun PlayerControls(
    engine: PlaybackEngine,
    ready: PlayerState.Ready,
    isPortrait: Boolean,
    speed: Double,
    showsChapters: Boolean,
    onAction: (PlayerAction) -> Unit,
    actions: PlayerControlActions,
) {
    Box(Modifier.fillMaxSize().background(Scrim)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = EdgeInset, vertical = ArclightSpace.xs)) {
            SideButtons(actions, Modifier.align(Alignment.Center))
            TopBar(engine, ready, isPortrait, actions, Modifier.align(Alignment.TopCenter))
            Box(Modifier.align(Alignment.BottomCenter)) {
                if (showsChapters) {
                    PlayerChapterStrip(engine, ready, actions)
                } else {
                    BottomBar(engine, ready, isPortrait, speed, onAction, actions)
                }
            }
        }
    }
}

@Composable
private fun TopBar(engine: PlaybackEngine, ready: PlayerState.Ready, isPortrait: Boolean, actions: PlayerControlActions, modifier: Modifier) {
    if (isPortrait) {
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
            TitleRow(ready, actions)
            TopButtons(engine, ready, actions)
        }
    } else {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { TitleRow(ready, actions) }
            TopButtons(engine, ready, actions)
        }
    }
}

@Composable
fun TitleRow(ready: PlayerState.Ready, actions: PlayerControlActions) {
    val item = ready.plan.item
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s), verticalAlignment = Alignment.CenterVertically) {
        RoundPlayerButton(ArclightIcons.X, "Close", actions.close)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.headline, style = ArclightTheme.typography.section, maxLines = 1, overflow = TextOverflow.Ellipsis)
            item.playerSubtitle?.let {
                Text(it, style = ArclightTheme.typography.secondary, modifier = Modifier.alpha(0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun TopButtons(engine: PlaybackEngine, ready: PlayerState.Ready, actions: PlayerControlActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        engine.downloadBytesPerSecond?.takeIf { ready.controls.showsDownloadSpeed }?.let {
            Text(
                TransferRate.label(it),
                style = ArclightTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
                modifier = Modifier.alpha(0.75f),
            )
        }
        if (ready.canCast) RoundPlayerButton(ArclightIcons.Cast, "Cast", actions.cast)
        RoundPlayerButton(ArclightIcons.Pip, "Picture in picture", actions.pictureInPicture)
        RoundPlayerButton(ArclightIcons.Fit, "Picture fit", actions.cycleFit)
    }
}

@Composable
private fun SideButtons(actions: PlayerControlActions, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundPlayerButton(ArclightIcons.Lock, "Lock controls", actions.lock)
        Spacer(Modifier.weight(1f))
        AnimatedVisibility(actions.rotate != null, enter = fadeIn(), exit = fadeOut()) {
            RoundPlayerButton(ArclightIcons.Rotate, "Rotate to match device", actions.rotate ?: {})
        }
    }
}

@Composable
private fun BottomBar(
    engine: PlaybackEngine,
    ready: PlayerState.Ready,
    isPortrait: Boolean,
    speed: Double,
    onAction: (PlayerAction) -> Unit,
    actions: PlayerControlActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(if (isPortrait) ArclightSpace.s else ArclightSpace.xxs)) {
        Timeline(engine, ready.trickplay, actions.interact)
        if (isPortrait) {
            Transport(engine, ready, onAction, actions, Modifier.align(Alignment.CenterHorizontally), ready.controls.showsSkipButtons, spacing = 22.dp)
            ToolRow(ready, speed, actions)
        } else {
            Box(Modifier.fillMaxWidth()) {
                ToolRow(ready, speed, actions)
                Transport(engine, ready, onAction, actions, Modifier.align(Alignment.Center), ready.controls.showsSkipButtons, spacing = 18.dp)
            }
        }
    }
}

@Composable
fun Transport(
    engine: PlaybackEngine,
    ready: PlayerState.Ready,
    onAction: (PlayerAction) -> Unit,
    actions: PlayerControlActions,
    modifier: Modifier,
    showsSkipButtons: Boolean,
    spacing: Dp,
    scale: Float = 1f,
) {
    val controls = ready.controls
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(spacing), verticalAlignment = Alignment.CenterVertically) {
        if (controls.showsEpisodeButtons && ready.previousItem != null) {
            BarPlayerButton(ArclightIcons.Previous, "Previous episode", { onAction(PlayerAction.PlayPreviousItem) }, size = 26.dp * scale)
        }
        if (showsSkipButtons) {
            SkipButton(controls.skipSeconds, isForward = false, { actions.skip(-controls.skipSeconds.toDouble()) }, scale)
        }
        PlayPauseButton(
            engine.isPlaying,
            (engine.currentTime / engine.duration.coerceAtLeast(1.0)).toFloat(),
            {
                engine.togglePlayback()
                actions.interact()
            },
            scale,
        )
        if (showsSkipButtons) {
            SkipButton(controls.skipSeconds, isForward = true, { actions.skip(controls.skipSeconds.toDouble()) }, scale)
        }
        if (controls.showsEpisodeButtons && ready.nextItem != null) {
            BarPlayerButton(ArclightIcons.Next, "Next episode", { onAction(PlayerAction.PlayNextItem) }, size = 26.dp * scale)
        }
    }
}

@Composable
fun PlayerChapterStrip(engine: PlaybackEngine, ready: PlayerState.Ready, actions: PlayerControlActions) {
    ChapterStrip(ready.chapters, ready.chapterIndexAt(engine.currentTime)) {
        engine.seek(it.startSeconds)
        actions.showChapters(false)
    }
}

@Composable
private fun ToolRow(ready: PlayerState.Ready, speed: Double, actions: PlayerControlActions) {
    Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        if (ready.chapters.size > 1) {
            BarPlayerButton(ArclightIcons.Chapters, "Chapters", { actions.showChapters(true) })
        }
        SpeedButton(speed) { actions.openPanel(PlayerPanelKind.Speed) }
        Spacer(Modifier.weight(1f))
        if (ready.plan.subtitleTracks.isNotEmpty()) {
            BarPlayerButton(ArclightIcons.Cc, "Subtitles", { actions.openPanel(PlayerPanelKind.Subtitles) }, isActive = ready.subtitles.streamIndex != null)
        }
        BarPlayerButton(ArclightIcons.Audio, "Audio", { actions.openPanel(PlayerPanelKind.Audio) })
        BarPlayerButton(ArclightIcons.Gear, "Settings", { actions.openPanel(PlayerPanelKind.Settings) })
    }
}

@Composable
fun Timeline(engine: PlaybackEngine, trickplay: Trickplay?, onInteract: () -> Unit) {
    var scrubTime by remember { mutableStateOf<Double?>(null) }
    val displayedTime = scrubTime ?: engine.currentTime
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s), verticalAlignment = Alignment.CenterVertically) {
        TimeLabel(playbackTimestamp(displayedTime))
        Box(Modifier.weight(1f)) {
            ScrubSlider(engine, displayedTime, onScrub = { scrubTime = it; onInteract() }) {
                scrubTime?.let(engine::seek)
                scrubTime = null
                onInteract()
            }
            val scrubbed = scrubTime
            if (trickplay != null && scrubbed != null) {
                SeekPreview(trickplay, scrubbed, (scrubbed / engine.duration.coerceAtLeast(1.0)).toFloat())
            }
        }
        TimeLabel("-" + playbackTimestamp((engine.duration - displayedTime).coerceAtLeast(0.0)))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScrubSlider(engine: PlaybackEngine, displayedTime: Double, onScrub: (Double) -> Unit, onScrubFinished: () -> Unit) {
    val duration = engine.duration.coerceAtLeast(1.0)
    Slider(
        value = displayedTime.toFloat(),
        onValueChange = { onScrub(it.toDouble()) },
        onValueChangeFinished = onScrubFinished,
        valueRange = 0f..duration.toFloat(),
        enabled = !engine.isLoading,
        thumb = { Box(Modifier.size(ThumbSize).background(Color.White, CircleShape)) },
        track = {
            ScrubTrack(
                played = (displayedTime / duration).toFloat(),
                buffered = (engine.bufferedTime / duration).toFloat(),
            )
        },
    )
}

@Composable
private fun ScrubTrack(played: Float, buffered: Float) {
    Box(Modifier.fillMaxWidth().height(TrackHeight).background(TrackBackground, CircleShape)) {
        Box(Modifier.fillMaxWidth(buffered.coerceIn(0f, 1f)).height(TrackHeight).background(BufferedTrack, CircleShape))
        Box(Modifier.fillMaxWidth(played.coerceIn(0f, 1f)).height(TrackHeight).background(ArclightTheme.colors.accent, CircleShape))
    }
}

@Composable
private fun TimeLabel(text: String) {
    Text(text, style = ArclightTheme.typography.caption.copy(fontFeatureSettings = "tnum"))
}

fun playbackTimestamp(seconds: Double): String {
    val total = seconds.toLong()
    val hours = total / 3600
    val minutes = total % 3600 / 60
    val secs = total % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, secs) else "%d:%02d".format(minutes, secs)
}
