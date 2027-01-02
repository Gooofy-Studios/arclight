package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.map
import org.koin.android.ext.android.get
import studio.gooofy.arclight.core.player.AudioTrack
import studio.gooofy.arclight.core.player.TrackChoices
import studio.gooofy.arclight.core.player.VersionOption
import studio.gooofy.arclight.features.library.presentation.DetailAction
import studio.gooofy.arclight.features.library.presentation.DetailState
import studio.gooofy.arclight.features.library.presentation.audioLabel
import studio.gooofy.arclight.features.library.presentation.subtitleLabel
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

private enum class TrackKind(val title: String) { Version("Choose a version"), Audio("Audio"), Subtitles("Subtitles") }

@Composable
fun TrackCards(tracks: TrackChoices, state: DetailState, focus: TvFocusMemory, onAction: (DetailAction) -> Unit) {
    var opened by remember { mutableStateOf<TrackKind?>(null) }
    Row(Modifier.forgets(focus).padding(top = 5.dp), Arrangement.spacedBy(9.dp)) {
        if (tracks.versions.size > 1) TrackCard("Version", tracks.selectedVersion?.label.orEmpty()) { opened = TrackKind.Version }
        TrackCard("Audio", state.audioLabel) { opened = TrackKind.Audio }
        TrackCard("Subtitles", state.subtitleLabel) { opened = TrackKind.Subtitles }
    }
    val close = { opened = null }
    val pick = { action: DetailAction ->
        close()
        onAction(action)
    }
    when (opened) {
        TrackKind.Version -> VersionPanel(tracks, state, onAction, close, pick)
        TrackKind.Audio -> TvChoicePanel(TrackKind.Audio.title, tracks.audioTracks.map { it.choice(tracks) }, close) { pick(DetailAction.SelectAudio(tracks.audioTracks[it].streamIndex)) }
        TrackKind.Subtitles -> TvChoicePanel(TrackKind.Subtitles.title, subtitleChoices(tracks), close) { pick(DetailAction.SelectSubtitle(tracks.subtitles.getOrNull(it - 1)?.streamIndex)) }
        null -> Unit
    }
}

@Composable
private fun TrackCard(label: String, value: String, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    TvPressable(onClick, 11.dp, Modifier.widthIn(min = 125.dp, max = 250.dp), container = colors.glass, contentAlignment = Alignment.CenterStart) { isFocused ->
        Column(Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
            Text(label, style = TvText.detail, color = if (isFocused) colors.onAccent else colors.muted)
            Text(value, style = TvText.cardTitle, color = if (isFocused) colors.onAccent else colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun VersionPanel(tracks: TrackChoices, state: DetailState, onAction: (DetailAction) -> Unit, onClose: () -> Unit, onPick: (DetailAction) -> Unit) {
    val versions = tracks.versions.map { TvChoice(it.label, it.summary, isSelected = it == tracks.selectedVersion) }
    val remember = TvChoice(state.remembersVersionLabel, if (tracks.isRemembered) "On" else "Off", ArclightIcons.CheckCircle)
    TvChoicePanel(TrackKind.Version.title, versions + remember, onClose, state.versionNote) { index ->
        val version = tracks.versions.getOrNull(index)
        if (version != null) onPick(DetailAction.SelectVersion(version)) else onAction(DetailAction.SetRemembersVersion(!tracks.isRemembered))
    }
}

val VersionOption.summary: String? get() = listOfNotNull("Best here".takeIf { isBest }, detail.ifEmpty { null }).joinToString(", ").ifEmpty { null }

val AudioTrack.note: String?
    get() = when {
        !isPlayable -> "Can't play on this device"
        isPassedThrough -> "Original sound"
        else -> null
    }

private fun AudioTrack.choice(tracks: TrackChoices) =
    TvChoice(label, note, isSelected = streamIndex == tracks.selection.audioStreamIndex, isEnabled = isPlayable)

private fun subtitleChoices(tracks: TrackChoices): List<TvChoice> {
    val selected = tracks.selection.subtitleStreamIndex
    return listOf(TvChoice("Off", isSelected = selected == null)) + tracks.subtitles.map { TvChoice(it.label, isSelected = it.streamIndex == selected) }
}
