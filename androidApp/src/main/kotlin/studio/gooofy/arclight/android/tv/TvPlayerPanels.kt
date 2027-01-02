package studio.gooofy.arclight.android.tv

import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import studio.gooofy.arclight.android.open
import studio.gooofy.arclight.android.player.DiagnosticRow
import studio.gooofy.arclight.android.player.PlaybackEngine
import studio.gooofy.arclight.android.player.SyncControl
import studio.gooofy.arclight.android.player.WHY_ROW
import studio.gooofy.arclight.android.player.playbackTimestamp
import studio.gooofy.arclight.android.player.streamKindLabel
import studio.gooofy.arclight.android.player.syncControl
import studio.gooofy.arclight.core.model.Chapter
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.VersionOption
import studio.gooofy.arclight.features.account.presentation.text
import studio.gooofy.arclight.features.account.presentation.title
import studio.gooofy.arclight.features.playback.domain.SubtitleBackground
import studio.gooofy.arclight.features.playback.domain.SubtitleColor
import studio.gooofy.arclight.features.playback.domain.SubtitleOpacity
import studio.gooofy.arclight.features.playback.domain.SubtitlePosition
import studio.gooofy.arclight.features.playback.domain.SubtitleSize
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
import studio.gooofy.arclight.features.playback.domain.SyncOffsets
import studio.gooofy.arclight.features.playback.domain.SyncTarget
import studio.gooofy.arclight.features.playback.domain.TvOutputSettings
import studio.gooofy.arclight.features.playback.presentation.PlaybackSpeed
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.VideoFit
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.features.playback.presentation.playbackExplanation
import studio.gooofy.arclight.features.pro.presentation.detail
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val PANEL_DIM = 0.2f
private val TrackRowHeight = 39.dp
private val InfoLabelWidth = 84.dp
private val onOrOff = listOf(false, true)

enum class TvPlayerPanel(val parent: TvPlayerPanel? = null) {
    Audio,
    Subtitles,
    SubtitleStyle(Subtitles),
    Settings,
    Quality(Settings),
    Version(Settings),
    Chapters(Settings),
    Info(Settings),
}

@Composable
fun TvPlayerPanelContent(
    panel: TvPlayerPanel,
    engine: PlaybackEngine,
    ready: PlayerState.Ready,
    view: TvPlayerView,
    output: TvOutputSettings,
    onOutputChange: (TvOutputSettings) -> Unit,
    onAction: (PlayerAction) -> Unit,
) {
    val close = { view.open(null) }
    val goUp = { view.open(panel.parent.takeIf { engine.errorMessage == null }) }
    when (panel) {
        TvPlayerPanel.Audio, TvPlayerPanel.Subtitles -> TrackPanel(ready, startsAtAudio = panel == TvPlayerPanel.Audio, output.sendsOriginalSound, onAction, goUp) { view.open(TvPlayerPanel.SubtitleStyle) }
        TvPlayerPanel.SubtitleStyle -> SubtitleStylePanel(ready, onAction, goUp)
        TvPlayerPanel.Settings -> SettingsPanel(ready, view, output, onOutputChange, onAction, goUp)
        TvPlayerPanel.Quality -> QualityPanel(ready, goUp) {
            close()
            onAction(PlayerAction.SelectQuality(it))
        }
        TvPlayerPanel.Version -> VersionPanel(ready, goUp) {
            close()
            onAction(PlayerAction.SelectVersion(it))
        }
        TvPlayerPanel.Chapters -> ChapterPanel(ready, engine.currentTime, goUp) {
            close()
            engine.seek(it.startSeconds)
        }
        TvPlayerPanel.Info -> InfoPanel(ready, engine.diagnosticRows, goUp)
    }
}

@Composable
private fun TrackPanel(
    ready: PlayerState.Ready,
    startsAtAudio: Boolean,
    sendsOriginalSound: Boolean,
    onAction: (PlayerAction) -> Unit,
    onClose: () -> Unit,
    onStyle: () -> Unit,
) {
    val entry = rememberEntry()
    val start = remember { if (startsAtAudio) ready.stream.audioStreamIndex else ready.subtitles.streamIndex }
    val hasAudioEntry = startsAtAudio && ready.plan.audioTracks.any { it.streamIndex == start }
    PlayerPanel("Audio and subtitles", entry, onClose) {
        TvLabel("Audio")
        ready.plan.audioTracks.forEach { track ->
            val isEnabled = track.isPlayable || ready.stream.isTranscoded
            TrackRow(
                track.label,
                track.streamIndex == ready.stream.audioStreamIndex,
                Modifier.entersAt(entry, hasAudioEntry && track.streamIndex == start),
                track.note.takeIf { !isEnabled || (sendsOriginalSound && !ready.stream.isTranscoded) },
                isEnabled,
            ) { if (isEnabled) onAction(PlayerAction.SelectAudio(track.streamIndex)) }
        }
        TvLabel("Subtitles", Modifier.padding(top = 12.dp))
        TrackRow("Off", ready.subtitles.streamIndex == null, Modifier.entersAt(entry, !hasAudioEntry && (startsAtAudio || start == null))) { onAction(PlayerAction.SelectSubtitle(null)) }
        ready.plan.subtitleTracks.forEach { track ->
            TrackRow(track.label, track.streamIndex == ready.subtitles.streamIndex, Modifier.entersAt(entry, !startsAtAudio && track.streamIndex == start)) {
                onAction(PlayerAction.SelectSubtitle(track.streamIndex))
            }
        }
        TvListRow("Subtitle style and timing", onStyle, Modifier.padding(top = 9.dp).fillMaxWidth(), icon = ArclightIcons.Cc, trailing = { TvChevron(it) })
    }
}

@Composable
private fun TrackRow(title: String, isSelected: Boolean, modifier: Modifier, subtitle: String? = null, isEnabled: Boolean = true, onClick: () -> Unit) =
    TvListRow(title, onClick, modifier.fillMaxWidth(), subtitle, isSelected, enabled = isEnabled, container = Color.Transparent, minHeight = TrackRowHeight)

@Composable
private fun SubtitleStylePanel(ready: PlayerState.Ready, onAction: (PlayerAction) -> Unit, onClose: () -> Unit) {
    val entry = rememberEntry()
    val style = ready.subtitleStyle
    val select = { changed: SubtitleStyle -> onAction(PlayerAction.UpdateSubtitleStyle(changed)) }
    PlayerPanel("Subtitle style and timing", entry, onClose, "Press left or right to change a setting.") {
        TvOptionRow("Size", SubtitleSize.entries, style.size, { it.label }, Modifier.entersAt(entry)) { select(style.copy(size = it)) }
        TvOptionRow("Color", SubtitleColor.entries, style.color, { it.label }) { select(style.copy(color = it)) }
        TvOptionRow("Background", SubtitleBackground.entries, style.background, { it.label }) { select(style.copy(background = it)) }
        if (style.background == SubtitleBackground.Box) {
            TvOptionRow("Opacity", SubtitleOpacity.options, style.boxOpacity, { it.label }) { select(style.copy(boxOpacity = it)) }
        }
        TvOptionRow("Position", SubtitlePosition.options, style.position, { it.label }) { select(style.copy(position = it)) }
        SyncRow(ready.syncControl(SyncTarget.Subtitles, "Subtitle delay", onAction))
    }
}

@Composable
private fun SettingsPanel(
    ready: PlayerState.Ready,
    view: TvPlayerView,
    output: TvOutputSettings,
    onOutputChange: (TvOutputSettings) -> Unit,
    onAction: (PlayerAction) -> Unit,
    onClose: () -> Unit,
) {
    val entry = rememberEntry()
    PlayerPanel("Settings", entry, onClose) {
        TvOptionRow("Speed", PlaybackSpeed.options, view.speed, PlaybackSpeed::label, Modifier.entersAt(entry)) { view.speed = it }
        TvOptionRow("Picture", VideoFit.entries, view.fit, VideoFit::label) { view.fit = it }
        SyncRow(ready.syncControl(SyncTarget.Audio, "Audio delay", onAction))
        if (ready.plan.qualities.size > 1) OpenRow("Quality", ready.stream.quality.label) { view.open(TvPlayerPanel.Quality) }
        if (ready.plan.versions.size > 1) OpenRow("Version", ready.plan.selectedVersion.label) { view.open(TvPlayerPanel.Version) }
        if (ready.chapters.isNotEmpty()) OpenRow("Chapters", "${ready.chapters.size}") { view.open(TvPlayerPanel.Chapters) }
        OpenRow("Playback info", ready.streamKindLabel) { view.open(TvPlayerPanel.Info) }
        TvLabel("Your TV", Modifier.padding(top = 12.dp))
        TvOptionRow("Match frame rate", onOrOff, output.matchesFrameRate, { if (it) "On" else "Off" }) { onOutputChange(output.copy(matchesFrameRate = it)) }
        TvOptionRow("Send original sound", onOrOff, output.sendsOriginalSound, { if (it) "Automatic" else "Off" }) { onOutputChange(output.copy(sendsOriginalSound = it)) }
    }
}

@Composable
private fun QualityPanel(ready: PlayerState.Ready, onClose: () -> Unit, onPick: (QualityOption) -> Unit) {
    val options = ready.plan.qualities
    val note = "Original plays the file as is. Lower options use less data but ask your server to convert the video."
    TvChoicePanel("Quality", options.map { TvChoice(it.label, "Direct play".takeIf { _ -> it.isOriginal }, isSelected = it == ready.stream.quality) }, onClose, note, PANEL_DIM) { onPick(options[it]) }
}

@Composable
private fun VersionPanel(ready: PlayerState.Ready, onClose: () -> Unit, onPick: (VersionOption) -> Unit) {
    val versions = ready.plan.versions
    TvChoicePanel("Version", versions.map { TvChoice(it.label, it.summary, isSelected = it == ready.plan.selectedVersion) }, onClose, dim = PANEL_DIM) { onPick(versions[it]) }
}

@Composable
private fun ChapterPanel(ready: PlayerState.Ready, seconds: Double, onClose: () -> Unit, onPick: (Chapter) -> Unit) {
    val current = ready.chapterIndexAt(seconds)
    val choices = ready.chapters.mapIndexed { index, chapter -> TvChoice(chapter.name ?: "Chapter ${index + 1}", playbackTimestamp(chapter.startSeconds), isSelected = index == current) }
    TvChoicePanel("Chapters", choices, onClose, dim = PANEL_DIM) { onPick(ready.chapters[it]) }
}

@Composable
private fun InfoPanel(ready: PlayerState.Ready, rows: List<DiagnosticRow>, onClose: () -> Unit) {
    val entry = rememberEntry()
    TvPanel("Playback info", entry, onClose, dim = PANEL_DIM) {
        Column(Modifier.padding(vertical = 14.dp).weight(1f, fill = false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(5.dp)) {
            (listOf(DiagnosticRow("Network", ready.networkLabel), DiagnosticRow("TV", LocalView.current.display.summary)) + rows.filter { it.label != WHY_ROW }).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(row.label, Modifier.width(InfoLabelWidth), style = TvText.detail, color = ArclightTheme.colors.muted)
                    Text(row.value, style = TvText.detail.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                }
            }
            Text(playbackExplanation(ready.plan, ready.stream).text, Modifier.padding(top = 8.dp), style = TvText.detail, color = ArclightTheme.colors.accent)
        }
        TvButton("Done", onClose, Modifier.entersAt(entry))
    }
}

@Composable
private fun PlayerPanel(title: String, entry: FocusRequester, onClose: () -> Unit, message: String? = null, content: @Composable ColumnScope.() -> Unit) {
    TvPanel(title, entry, onClose, message, PANEL_DIM) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = TvSpace.ring), Arrangement.spacedBy(5.dp), content = content)
    }
}

@Composable
private fun OpenRow(title: String, value: String, onClick: () -> Unit) = TvListRow(title, onClick, Modifier.fillMaxWidth(), value, trailing = { TvChevron(it) })

@Composable
private fun SyncRow(sync: SyncControl) = TvStepRow(sync.title, SyncOffsets.label(sync.seconds), sync.onReset, onStep = sync.onAdjust)
