package studio.gooofy.arclight.android.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val TRANSPORT_SCALE = 1.8f
private val TopButtonSize = 46.dp
private val ToolButtonSize = 54.dp
private val EdgeInset = 16.dp
private val StatusIconSize = 20.dp

@Composable
fun CastingControls(
    engine: PlaybackEngine,
    ready: PlayerState.Ready,
    label: String,
    showsChapters: Boolean,
    onAction: (PlayerAction) -> Unit,
    actions: PlayerControlActions,
) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = EdgeInset, vertical = ArclightSpace.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.s),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { TitleRow(ready, actions) }
            actions.rotate?.let { RoundPlayerButton(ArclightIcons.Rotate, "Rotate to match device", it, diameter = TopButtonSize) }
            RoundPlayerButton(ArclightIcons.Cast, "Cast", actions.cast, isActive = true, diameter = TopButtonSize)
        }
        Spacer(Modifier.weight(1f))
        CastingStatus(label, engine.isLoading)
        Transport(engine, ready, onAction, actions, Modifier, showsSkipButtons = true, spacing = ArclightSpace.xl, scale = TRANSPORT_SCALE)
        Spacer(Modifier.weight(1f))
        Timeline(engine, ready.trickplay, actions.interact)
        if (showsChapters) {
            PlayerChapterStrip(engine, ready, actions)
        } else {
            CastingTools(ready, actions)
        }
    }
}

@Composable
private fun CastingStatus(label: String, isLoading: Boolean) {
    Row(Modifier.alpha(0.85f), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs), verticalAlignment = Alignment.CenterVertically) {
        if (isLoading) {
            CircularProgressIndicator(Modifier.size(StatusIconSize), color = Color.White, strokeWidth = 2.dp)
        } else {
            Icon(ArclightIcons.Cast, contentDescription = null, tint = Color.White, modifier = Modifier.size(StatusIconSize))
        }
        Text(label, style = ArclightTheme.typography.bodyStrong)
    }
}

@Composable
private fun CastingTools(ready: PlayerState.Ready, actions: PlayerControlActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xl), verticalAlignment = Alignment.CenterVertically) {
        if (ready.chapters.size > 1) {
            ToolButton(ArclightIcons.Chapters, "Chapters", { actions.showChapters(true) })
        }
        if (ready.allowsSubtitles && ready.plan.subtitleTracks.isNotEmpty()) {
            ToolButton(ArclightIcons.Cc, "Subtitles", { actions.openPanel(PlayerPanelKind.Subtitles) }, isActive = ready.subtitles.streamIndex != null)
        }
        ToolButton(ArclightIcons.Audio, "Audio", { actions.openPanel(PlayerPanelKind.Audio) })
        if (ready.device == null) {
            ToolButton(ArclightIcons.Hq, "Quality", { actions.openPanel(PlayerPanelKind.Quality) })
        }
        ToolButton(ArclightIcons.Info, "Info", { actions.openPanel(PlayerPanelKind.Info) })
    }
}

@Composable
private fun ToolButton(icon: ImageVector, description: String, onClick: () -> Unit, isActive: Boolean = false) =
    RoundPlayerButton(icon, description, onClick, isActive, ToolButtonSize)
