package studio.gooofy.arclight.android.tv.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings
import studio.gooofy.arclight.features.playback.domain.TvOutputSettings
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.PlayerControlRow
import studio.gooofy.arclight.features.playback.presentation.deviceOptionLabel
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.features.playback.presentation.remoteRows
import studio.gooofy.arclight.ui.theme.ArclightIcons

@Composable
fun TvPlaybackSettings(viewModel: PlaybackSettingsViewModel, output: TvOutputSettings, onOutputChange: (TvOutputSettings) -> Unit) {
    val watchedThreshold by viewModel.watchedThreshold.collectAsStateWithLifecycle()
    val bufferSize by viewModel.bufferSize.collectAsStateWithLifecycle()
    val warnsAwayFromServer by viewModel.warnsAwayFromServer.collectAsStateWithLifecycle()
    val episodes by viewModel.episodes.collectAsStateWithLifecycle()
    val controls by viewModel.controls.collectAsStateWithLifecycle()
    val act = viewModel::onAction
    SettingsPage("Playback") {
        SettingsGroup("Your TV") {
            SwitchRow("Match frame rate", output.matchesFrameRate, { onOutputChange(output.copy(matchesFrameRate = it)) }, "Switches the TV to the speed of the film, so motion looks right", ArclightIcons.Sync)
            ChoiceRow(
                "Send original sound",
                listOf(true, false),
                output.sendsOriginalSound,
                { if (it) "Automatic" else "Off" },
                "Passes TrueHD and DTS to a soundbar or receiver",
                ArclightIcons.Audio,
            ) { onOutputChange(output.copy(sendsOriginalSound = it)) }
        }
        SettingsGroup("Watching") {
            AudioLanguageRow(viewModel)
            ChoiceRow("Skip intros", viewModel.skipModes, episodes.introSkip, { it.label }) { act(PlaybackSettingsAction.SelectIntroSkip(it)) }
            ChoiceRow("Skip credits", viewModel.skipModes, episodes.creditsSkip, { it.label }) { act(PlaybackSettingsAction.SelectCreditsSkip(it)) }
            SwitchRow("Play next episode", episodes.playsNextEpisode, { act(PlaybackSettingsAction.SetPlaysNextEpisode(it)) }, "Asks if you're still watching after 3")
            ChoiceRow("Mark as watched at", viewModel.watchedThresholds, watchedThreshold, { it.label }) { act(PlaybackSettingsAction.SelectWatchedThreshold(it)) }
            ChoiceRow("Buffer size", viewModel.bufferSizes, bufferSize, { it.label }, "How much of a video loads ahead") { act(PlaybackSettingsAction.SelectBufferSize(it)) }
            SwitchRow("Warn when away from your server", warnsAwayFromServer, { act(PlaybackSettingsAction.SetWarnsAwayFromServer(it)) }, "Asks before a video plays over the internet")
        }
        SettingsGroup("Video player") {
            controls.remoteRows().forEach { row -> ControlRow(row) { act(PlaybackSettingsAction.UpdateControls(it)) } }
        }
    }
}

@Composable
private fun AudioLanguageRow(viewModel: PlaybackSettingsViewModel) {
    val setting by viewModel.audioLanguage.collectAsStateWithLifecycle()
    ChoiceRow("Audio language", listOf<AudioLanguage?>(null) + viewModel.languages, setting.chosen, { it?.name ?: setting.deviceOptionLabel }, value = setting.label) {
        viewModel.onAction(PlaybackSettingsAction.SelectAudioLanguage(it))
    }
}

@Composable
private fun ControlRow(row: PlayerControlRow, onUpdate: (PlayerControlSettings) -> Unit) = when (row) {
    is PlayerControlRow.Toggle -> SwitchRow(row.title, row.isOn, { onUpdate(row.toggled) }, row.subtitle)
    is PlayerControlRow.Choice -> ChoiceRow(row.title, row.options, row.selected, { it.label }, row.subtitle) { onUpdate(it.chosen) }
}
