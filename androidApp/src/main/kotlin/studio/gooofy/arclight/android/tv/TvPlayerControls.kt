package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.gooofy.arclight.android.open
import studio.gooofy.arclight.android.player.PREVIEW_RATIO
import studio.gooofy.arclight.android.player.PlaybackEngine
import studio.gooofy.arclight.android.player.PreviewFrame
import studio.gooofy.arclight.android.player.floatingAbove
import studio.gooofy.arclight.android.player.playbackTimestamp
import studio.gooofy.arclight.android.player.rememberPauseClock
import studio.gooofy.arclight.android.player.skipLabel
import studio.gooofy.arclight.features.account.presentation.text
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.playerSubtitle
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.pro.presentation.detail
import studio.gooofy.arclight.ui.components.Filament
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val TOP_SHADE_END = 0.24f
private const val BOTTOM_SHADE_START = 0.56f
private const val BUTTON_ALPHA = 0.72f
private const val PLAY_ALPHA = 0.85f
private val BarHeight = 4.dp
private val KnobSize = 13.dp
private val BarBottom = 103.dp
private val TimesBottom = 75.dp
private val SeekBarHeight = 6.dp
private val SeekKnobSize = 17.dp
private val SeekBarBottom = 100.dp
private val SeekTimesBottom = 67.dp
private val PreviewWidth = 240.dp
private val PreviewRadius = 11.dp
private val PreviewGap = 23.dp
private val PlayWidth = 65.dp
private val PlayHeight = 42.dp

@Composable
fun TvPlayerControls(ready: PlayerState.Ready, engine: PlaybackEngine, view: TvPlayerView, remote: TvPlayerRemote, entry: FocusRequester, onAction: (PlayerAction) -> Unit) {
    PlayerChrome(ready, engine, view.speed) {
        Filament(
            engine.fractionAt(engine.currentTime),
            Modifier.align(Alignment.BottomStart).padding(bottom = BarBottom),
            thickness = BarHeight,
            buffered = engine.fractionAt(engine.bufferedTime),
            tipSize = KnobSize,
        )
        PlayerTimes(playbackTimestamp(engine.currentTime), engine.currentTime, engine, TimesBottom)
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = TvSpace.top), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
            PlaybackButtons(ready, engine, remote, entry, onAction)
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(bottom = TvSpace.top + 1.dp), Arrangement.spacedBy(11.dp)) {
            TvCircleButton(ArclightIcons.Cc, "Subtitles", { view.open(TvPlayerPanel.Subtitles) }, isOn = ready.subtitles.streamIndex != null)
            TvCircleButton(ArclightIcons.Audio, "Audio", { view.open(TvPlayerPanel.Audio) })
            TvCircleButton(ArclightIcons.Gear, "Settings", { view.open(TvPlayerPanel.Settings) })
        }
    }
}

@Composable
private fun PlaybackButtons(ready: PlayerState.Ready, engine: PlaybackEngine, remote: TvPlayerRemote, entry: FocusRequester, onAction: (PlayerAction) -> Unit) {
    val controls = ready.controls
    if (controls.showsEpisodeButtons && ready.previousItem != null) {
        TvCircleButton(ArclightIcons.Previous, "Previous", { onAction(PlayerAction.PlayPreviousItem) })
    }
    if (controls.showsSkipButtons) SkipTimeButton(controls.skipSeconds, isForward = false, remote)
    PlayButton(engine.isPlaying, remote::togglePlayback, Modifier.entersAt(entry))
    if (controls.showsSkipButtons) SkipTimeButton(controls.skipSeconds, isForward = true, remote)
    if (controls.showsEpisodeButtons && ready.nextItem != null) {
        TvCircleButton(ArclightIcons.Next, "Next", { onAction(PlayerAction.PlayNextItem) })
    }
}

@Composable
private fun PlayButton(isPlaying: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = ArclightTheme.colors
    TvPressable(onClick, PlayHeight / 2, modifier.size(PlayWidth, PlayHeight), container = colors.surface.copy(alpha = PLAY_ALPHA)) { isFocused ->
        Icon(
            if (isPlaying) ArclightIcons.Pause else ArclightIcons.Play,
            if (isPlaying) "Pause" else "Play",
            Modifier.size(21.dp),
            tint = if (isFocused) colors.onAccent else colors.text,
        )
    }
}

@Composable
private fun SkipTimeButton(seconds: Int, isForward: Boolean, remote: TvPlayerRemote) {
    val colors = ArclightTheme.colors
    TvPressable({ remote.skip(isForward) }, ArclightRadius.pill, Modifier.size(40.dp), container = colors.surface.copy(alpha = BUTTON_ALPHA)) { isFocused ->
        if (!isFocused) Box(Modifier.matchParentSize().border(1.5.dp, colors.line, CircleShape))
        Text(skipLabel(seconds, isForward), style = TvText.cardTitle.copy(fontWeight = FontWeight.Bold), color = if (isFocused) colors.onAccent else colors.text)
    }
}

@Composable
fun TvSeekView(ready: PlayerState.Ready, engine: PlaybackEngine, target: Double, speed: Double) {
    PlayerChrome(ready, engine, speed) {
        val fraction = engine.fractionAt(target)
        BoxWithConstraints(Modifier.align(Alignment.BottomStart).padding(bottom = SeekBarBottom).fillMaxWidth()) {
            Filament(fraction, thickness = SeekBarHeight)
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = maxWidth * fraction - SeekKnobSize / 2)
                    .requiredSize(SeekKnobSize)
                    .focusRing(isFocused = true, SeekKnobSize / 2)
                    .background(ArclightTheme.colors.ringMark, CircleShape),
            )
            Column(Modifier.floatingAbove(fraction, PreviewGap), Arrangement.spacedBy(13.dp), Alignment.CenterHorizontally) {
                ready.trickplay?.let {
                    PreviewFrame(it, target, Modifier.width(PreviewWidth).aspectRatio(PREVIEW_RATIO).focusRing(isFocused = true, PreviewRadius).clip(RoundedCornerShape(PreviewRadius)))
                }
                Text(playbackTimestamp(target), style = TvText.control.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
            }
        }
        PlayerTimes("OK to play from here, Back to cancel", target, engine, SeekTimesBottom, Color.White.copy(alpha = 0.8f))
    }
}

@Composable
private fun PlayerChrome(ready: PlayerState.Ready, engine: PlaybackEngine, speed: Double, content: @Composable BoxScope.() -> Unit) {
    val shade = Brush.verticalGradient(
        0f to Color.Black.copy(alpha = 0.67f),
        TOP_SHADE_END to Color.Transparent,
        BOTTOM_SHADE_START to Color.Transparent,
        1f to Color.Black.copy(alpha = 0.87f),
    )
    Box(Modifier.fillMaxSize().background(shade).padding(horizontal = TvSpace.edge)) {
        Column(Modifier.padding(top = TvSpace.top).width(560.dp), Arrangement.spacedBy(4.dp)) {
            Text(ready.plan.item.headline, style = TvText.panel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            ready.plan.item.playerSubtitle?.let { Text(it, style = TvText.detail.copy(fontSize = 13.sp), color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        PlayerClock(engine, speed, Modifier.align(Alignment.TopEnd).padding(top = TvSpace.top))
        content()
    }
}

@Composable
private fun PlayerClock(engine: PlaybackEngine, speed: Double, modifier: Modifier) {
    val clock = rememberPauseClock(engine.duration - engine.currentTime, speed)
    Column(modifier, Arrangement.spacedBy(3.dp), Alignment.End) {
        Text(clock.now, style = ArclightTheme.typography.bodyStrong)
        if (engine.duration > 0) Text("Ends at ${clock.endsAt}", style = TvText.detail.copy(fontSize = 12.5.sp), color = Color.White.copy(alpha = 0.8f))
    }
}

@Composable
private fun BoxScope.PlayerTimes(leading: String, position: Double, engine: PlaybackEngine, bottom: Dp, leadingColor: Color = Color.White) {
    val style = TvText.control.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
    Row(Modifier.align(Alignment.BottomStart).padding(bottom = bottom).fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(leading, style = style, color = leadingColor)
        if (engine.duration > 0) Text("-${playbackTimestamp((engine.duration - position).coerceAtLeast(0.0))}", style = style)
    }
}

private fun PlaybackEngine.fractionAt(seconds: Double): Float = if (duration > 0) (seconds / duration).toFloat() else 0f
