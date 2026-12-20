package studio.gooofy.arclight.android.player

import studio.gooofy.arclight.ui.components.PanelOptionRow
import studio.gooofy.arclight.ui.components.PanelTag
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.playback.domain.HoldSpeed
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings
import studio.gooofy.arclight.features.playback.domain.SyncTarget
import studio.gooofy.arclight.features.playback.presentation.PlaybackSpeed
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.playbackExplanation
import studio.gooofy.arclight.features.playback.presentation.summary
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

enum class PlayerPanelKind { Audio, Subtitles, SubtitleStyle, Speed, Settings, Quality, Version, Info, Cast }

private const val WHY_ROW = "Why"
private val InfoCardWidth = 470.dp
private val InfoLabelWidth = 96.dp

@Composable
fun PlayerPanelContent(
    kind: PlayerPanelKind,
    engine: PlaybackEngine,
    ready: PlayerState.Ready,
    isSheet: Boolean,
    speed: Double,
    onSpeed: (Double) -> Unit,
    onAction: (PlayerAction) -> Unit,
    onOpen: (PlayerPanelKind?) -> Unit,
) {
    val close = { onOpen(null) }
    when (kind) {
        PlayerPanelKind.Audio -> AudioPanel(ready, isSheet, onAction, close)
        PlayerPanelKind.Subtitles -> SubtitlePanel(ready, isSheet, onAction, onOpen)
        PlayerPanelKind.SubtitleStyle -> SubtitleStylePanel(ready, isSheet, onAction, close)
        PlayerPanelKind.Speed -> SpeedPanel(speed, isSheet, onSpeed, close)
        PlayerPanelKind.Settings -> SettingsPanel(ready, isSheet, onAction, onOpen)
        PlayerPanelKind.Quality -> QualityPanel(ready, isSheet, onAction, close)
        PlayerPanelKind.Version -> VersionPanel(ready, isSheet, onAction, close)
        PlayerPanelKind.Info -> PlaybackInfoCard(engine.diagnosticRows, ready, close)
        PlayerPanelKind.Cast -> CastPanel(ready, isSheet, onAction, close)
    }
}

@Composable
private fun AudioPanel(ready: PlayerState.Ready, isSheet: Boolean, onAction: (PlayerAction) -> Unit, close: () -> Unit) {
    PlayerPanel("Audio", isSheet, close, footer = { PanelSyncFooter(ready.syncControl(SyncTarget.Audio, "Audio delay", onAction)) }) {
        ready.plan.audioTracks.forEach { track ->
            val isEnabled = track.isPlayable || ready.stream.isTranscoded
            PanelOptionRow(
                title = if (isEnabled) track.label else "${track.label} (not supported)",
                isSelected = track.streamIndex == ready.stream.audioStreamIndex,
                isEnabled = isEnabled,
                onClick = { onAction(PlayerAction.SelectAudio(track.streamIndex)) },
            )
        }
    }
}

@Composable
private fun SubtitlePanel(ready: PlayerState.Ready, isSheet: Boolean, onAction: (PlayerAction) -> Unit, onOpen: (PlayerPanelKind?) -> Unit) {
    val footer: @Composable ColumnScope.() -> Unit = {
        if (ready.device == null) {
            HorizontalDivider(color = ArclightTheme.colors.line)
            PanelNavigationRow("Style", ready.subtitleStyle.summary) { onOpen(PlayerPanelKind.SubtitleStyle) }
            PanelSyncFooter(ready.syncControl(SyncTarget.Subtitles, "Subtitle delay", onAction))
        }
    }
    PlayerPanel("Subtitles", isSheet, onClose = { onOpen(null) }, footer = footer) {
        PanelOptionRow("Off", ready.subtitles.streamIndex == null, onClick = { onAction(PlayerAction.SelectSubtitle(null)) })
        ready.plan.subtitleTracks.forEach { track ->
            PanelOptionRow(track.label, track.streamIndex == ready.subtitles.streamIndex, onClick = { onAction(PlayerAction.SelectSubtitle(track.streamIndex)) })
        }
    }
}

@Composable
private fun SpeedPanel(speed: Double, isSheet: Boolean, onSpeed: (Double) -> Unit, close: () -> Unit) {
    PlayerPanel("Speed", isSheet, close) {
        PlaybackSpeed.options.forEach { option ->
            PanelOptionRow(PlaybackSpeed.label(option), option == speed, onClick = {
                onSpeed(option)
                close()
            })
        }
    }
}

@Composable
private fun QualityPanel(ready: PlayerState.Ready, isSheet: Boolean, onAction: (PlayerAction) -> Unit, close: () -> Unit) {
    PlayerPanel("Quality", isSheet, close, footer = { QualityNote() }) {
        ready.plan.qualities.forEach { option ->
            PanelOptionRow(option.label, option == ready.stream.quality, tag = if (option.isOriginal) "Direct play" else null, onClick = {
                onAction(PlayerAction.SelectQuality(option))
                close()
            })
        }
    }
}

@Composable
private fun QualityNote() {
    HorizontalDivider(color = ArclightTheme.colors.line)
    Text(
        "Original plays the file as is. Lower options save data but ask your server to convert the video.",
        style = ArclightTheme.typography.secondary,
        color = ArclightTheme.colors.muted,
        modifier = Modifier.padding(horizontal = 22.dp, vertical = ArclightSpace.s),
    )
}

@Composable
private fun VersionPanel(ready: PlayerState.Ready, isSheet: Boolean, onAction: (PlayerAction) -> Unit, close: () -> Unit) {
    PlayerPanel("Version", isSheet, close) {
        ready.plan.versions.forEach { option ->
            PanelOptionRow(
                option.label,
                option == ready.plan.selectedVersion,
                onClick = {
                    onAction(PlayerAction.SelectVersion(option))
                    close()
                },
                subtitle = option.detail.ifEmpty { null },
                tag = "Best here".takeIf { option.isBest },
            )
        }
    }
}

@Composable
private fun SettingsPanel(ready: PlayerState.Ready, isSheet: Boolean, onAction: (PlayerAction) -> Unit, onOpen: (PlayerPanelKind?) -> Unit) {
    val controls = ready.controls
    val update = { changed: PlayerControlSettings -> onAction(PlayerAction.UpdateControls(changed)) }
    PlayerPanel("Settings", isSheet, onClose = { onOpen(null) }) {
        PanelSectionHeader("Playback")
        if (ready.plan.qualities.size > 1) {
            PanelNavigationRow("Quality", ready.stream.quality.label) { onOpen(PlayerPanelKind.Quality) }
        }
        if (ready.plan.versions.size > 1) {
            PanelNavigationRow("Version", ready.plan.selectedVersion.label) { onOpen(PlayerPanelKind.Version) }
        }
        PanelNavigationRow("Playback info", ready.streamKindLabel) { onOpen(PlayerPanelKind.Info) }
        PanelToggleRow("Volume boost", controls.boostsVolume, subtitle = "Swipe up past 100% for up to 200%") {
            update(controls.copy(boostsVolume = it))
        }
        PanelSectionHeader("Buttons")
        PanelToggleRow("Previous and next", controls.showsEpisodeButtons) { update(controls.copy(showsEpisodeButtons = it)) }
        PanelToggleRow("Skip buttons", controls.showsSkipButtons) { update(controls.copy(showsSkipButtons = it)) }
        PanelChoiceRow("Skip length", PlayerControlSettings.SKIP_OPTIONS.map { it to "${it}s" }, controls.skipSeconds) {
            update(controls.copy(skipSeconds = it))
        }
        PanelToggleRow("Download speed", controls.showsDownloadSpeed) { update(controls.copy(showsDownloadSpeed = it)) }
        PanelSectionHeader("Gestures")
        PanelToggleRow("Double tap to skip", controls.doubleTapSkips) { update(controls.copy(doubleTapSkips = it)) }
        PanelToggleRow("Swipe for volume and brightness", controls.swipeAdjusts) { update(controls.copy(swipeAdjusts = it)) }
        PanelToggleRow("Swipe sideways to seek", controls.swipeSeeks) { update(controls.copy(swipeSeeks = it)) }
        PanelToggleRow("Auto-rotate", controls.autoRotates) { update(controls.copy(autoRotates = it)) }
        PanelChoiceRow("Hold to speed up", HoldSpeed.entries.map { it to it.label }, controls.holdSpeed) {
            update(controls.copy(holdSpeed = it))
        }
    }
}

@Composable
private fun PlaybackInfoCard(rows: List<DiagnosticRow>, ready: PlayerState.Ready, close: () -> Unit) {
    val colors = ArclightTheme.colors
    Column(
        Modifier.padding(PanelInset).widthIn(max = InfoCardWidth).panelSurface().padding(horizontal = ArclightSpace.xl, vertical = ArclightSpace.l),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
            Text("Playback info", style = ArclightTheme.typography.section, color = colors.text)
            PanelTag(ready.streamKindLabel)
            Spacer(Modifier.weight(1f))
            PanelCloseButton(close)
        }
        SelectionContainer {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoRow(DiagnosticRow("Network", ready.networkLabel))
                rows.filter { it.label != WHY_ROW }.forEach { InfoRow(it) }
                Text(
                    playbackExplanation(ready.plan, ready.stream).text,
                    style = ArclightTheme.typography.secondary,
                    color = colors.text,
                    modifier = Modifier
                        .padding(top = ArclightSpace.xs)
                        .fillMaxWidth()
                        .background(colors.accent.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                        .padding(ArclightSpace.s),
                )
            }
        }
    }
}

@Composable
private fun InfoRow(row: DiagnosticRow) {
    Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        Text(row.label, Modifier.width(InfoLabelWidth), style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.muted)
        Text(
            row.value,
            style = ArclightTheme.typography.secondary.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            color = ArclightTheme.colors.text,
        )
    }
}

private val PlayerState.Ready.streamKindLabel: String get() = if (stream.isTranscoded) "Converted" else "Direct play"
