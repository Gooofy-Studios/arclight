package studio.gooofy.arclight.android.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.playback.domain.SyncTarget
import studio.gooofy.arclight.features.playback.domain.Trickplay
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val SKIP_SECONDS = 10.0
private val Scrim = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.6f),
    0.3f to Color.Transparent,
    0.55f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.85f),
)
private val ChipBackground = Color.White.copy(alpha = 0.15f)
private val TrackBackground = Color.White.copy(alpha = 0.28f)
private val ChromeInset = 24.dp

@Composable
fun PlayerChrome(
    engine: PlaybackEngine,
    ready: PlayerState.Ready,
    onAction: (PlayerAction) -> Unit,
    onBack: () -> Unit,
    showsDiagnostics: Boolean,
    onToggleDiagnostics: () -> Unit,
    onMenuOpenChange: (Boolean) -> Unit,
    onInteract: () -> Unit,
    showsChapters: Boolean,
    onShowChapters: (Boolean) -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Scrim)) {
        PlayerTitleBar(ready, onBack, Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(horizontal = ChromeInset, vertical = ArclightSpace.s))
        if (engine.isLoading) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = ArclightTheme.colors.accent)
        } else {
            Transport(engine, onInteract, Modifier.align(Alignment.Center))
        }
        Column(
            Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(horizontal = ChromeInset, vertical = ArclightSpace.s),
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        ) {
            if (showsChapters) {
                ChapterStrip(ready.chapters, ready.chapterIndexAt(engine.currentTime)) {
                    engine.seek(it.startSeconds)
                    onShowChapters(false)
                }
            } else {
                Timeline(engine, ready.trickplay, onInteract)
                TrackChips(ready, onAction, showsDiagnostics, onToggleDiagnostics, onMenuOpenChange) { onShowChapters(true) }
            }
        }
    }
}

@Composable
private fun PlayerTitleBar(ready: PlayerState.Ready, onBack: () -> Unit, modifier: Modifier) {
    val item = ready.plan.item
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.m), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(ArclightIcons.X, contentDescription = "Close", modifier = Modifier.size(24.dp)) }
        Column {
            Text(item.title, style = ArclightTheme.typography.section)
            item.year?.let { Text(it.toString(), style = ArclightTheme.typography.secondary, color = Color.White.copy(alpha = 0.78f)) }
        }
    }
}

@Composable
private fun Transport(engine: PlaybackEngine, onInteract: () -> Unit, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(56.dp), verticalAlignment = Alignment.CenterVertically) {
        TransportButton(ArclightIcons.R10, "Back 10 seconds", onInteract) { engine.seek(engine.currentTime - SKIP_SECONDS) }
        PlayPauseButton(engine.isPlaying) {
            engine.togglePlayback()
            onInteract()
        }
        TransportButton(ArclightIcons.F10, "Forward 10 seconds", onInteract) { engine.seek(engine.currentTime + SKIP_SECONDS) }
    }
}

@Composable
private fun PlayPauseButton(isPlaying: Boolean, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Box(
        Modifier
            .size(76.dp)
            .shadow(16.dp, CircleShape)
            .background(colors.accent, CircleShape)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (isPlaying) ArclightIcons.Pause else ArclightIcons.Play,
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = colors.onAccent,
            modifier = Modifier.size(30.dp),
        )
    }
}

@Composable
private fun TransportButton(icon: ImageVector, description: String, onInteract: () -> Unit, action: () -> Unit) {
    IconButton(
        onClick = {
            action()
            onInteract()
        },
        modifier = Modifier.size(52.dp),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(34.dp))
    }
}

@Composable
private fun Timeline(engine: PlaybackEngine, trickplay: Trickplay?, onInteract: () -> Unit) {
    var scrubTime by remember { mutableStateOf<Double?>(null) }
    val displayedTime = scrubTime ?: engine.currentTime
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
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
    val accent = ArclightTheme.colors.accent
    Slider(
        value = displayedTime.toFloat(),
        onValueChange = { onScrub(it.toDouble()) },
        onValueChangeFinished = onScrubFinished,
        valueRange = 0f..engine.duration.coerceAtLeast(1.0).toFloat(),
        enabled = !engine.isLoading,
        thumb = { Box(Modifier.size(16.dp).background(Color.White, CircleShape)) },
        track = { state ->
            SliderDefaults.Track(
                sliderState = state,
                modifier = Modifier.height(6.dp),
                colors = SliderDefaults.colors(activeTrackColor = accent, inactiveTrackColor = TrackBackground),
                thumbTrackGapSize = 0.dp,
                drawStopIndicator = null,
            )
        },
    )
}

@Composable
private fun TrackChips(
    ready: PlayerState.Ready,
    onAction: (PlayerAction) -> Unit,
    showsDiagnostics: Boolean,
    onToggleDiagnostics: () -> Unit,
    onMenuOpenChange: (Boolean) -> Unit,
    onShowChapters: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
            TrackMenus(ready, onAction, onMenuOpenChange)
            PlayerChip(ArclightIcons.Info, "Info", isActive = showsDiagnostics, onClick = onToggleDiagnostics)
        }
        if (ready.chapters.size > 1) {
            PlayerChip(ArclightIcons.Chapters, "Chapters", onClick = onShowChapters)
        }
    }
}

@Composable
private fun TrackMenus(ready: PlayerState.Ready, onAction: (PlayerAction) -> Unit, onMenuOpenChange: (Boolean) -> Unit) {
    val plan = ready.plan
    val stream = ready.stream
    AudioMenu(
        tracks = plan.audioTracks,
        selected = stream.audioStreamIndex,
        convertsAudio = stream.isTranscoded,
        sync = ready.syncControl(SyncTarget.Audio, "Audio sync", onAction),
        onSelect = { onAction(PlayerAction.SelectAudio(it)) },
        onOpenChange = onMenuOpenChange,
    )
    if (plan.subtitleTracks.isNotEmpty()) {
        SubtitleMenu(
            tracks = plan.subtitleTracks,
            selected = ready.subtitles.streamIndex,
            sync = ready.syncControl(SyncTarget.Subtitles, "Subtitle sync", onAction),
            onSelect = { onAction(PlayerAction.SelectSubtitle(it)) },
            onOpenChange = onMenuOpenChange,
        )
    }
    if (plan.versions.size > 1) {
        VersionMenu(
            options = plan.versions,
            selected = plan.selectedVersion,
            onSelect = { onAction(PlayerAction.SelectVersion(it.id)) },
            onOpenChange = onMenuOpenChange,
        )
    }
    if (plan.qualities.size > 1) {
        QualityMenu(
            options = plan.qualities,
            selected = stream.quality,
            onSelect = { onAction(PlayerAction.SelectQuality(it)) },
            onOpenChange = onMenuOpenChange,
        )
    }
}

@Composable
fun PlayerChip(icon: ImageVector, label: String, isActive: Boolean = false, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    val content = if (isActive) colors.onAccent else Color.White
    Row(
        Modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(if (isActive) colors.accent else ChipBackground)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 15.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        Text(label, style = ArclightTheme.typography.bodyStrong, color = content)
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
