package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.PlayerControlRow
import studio.gooofy.arclight.features.playback.presentation.PlayerControlSection
import studio.gooofy.arclight.features.playback.presentation.rows
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.components.ToggleRow
import studio.gooofy.arclight.ui.theme.ArclightSpace

@Composable
fun PlayerSettingsScreen(viewModel: PlaybackSettingsViewModel, onBack: () -> Unit, contentPadding: PaddingValues) {
    val controls by viewModel.controls.collectAsStateWithLifecycle()
    SettingsPage("Video player", onBack, contentPadding) {
        PlayerControlSection.entries.forEach { section ->
            SettingsGroup(header = section.title) {
                controls.rows(section, canBoostVolume = true).forEachIndexed { index, row ->
                    if (index > 0) ListDivider()
                    ControlSettingRow(row) { viewModel.onAction(PlaybackSettingsAction.UpdateControls(it)) }
                }
            }
        }
    }
}

@Composable
private fun ControlSettingRow(row: PlayerControlRow, onUpdate: (PlayerControlSettings) -> Unit) = when (row) {
    is PlayerControlRow.Toggle -> ToggleRow(row.title, row.isOn, { onUpdate(row.toggled) }, subtitle = row.subtitle)
    is PlayerControlRow.Choice -> if (row.subtitle != null) WideChoiceRow(row, onUpdate) else ListRow(
        row.title,
        showsChevron = false,
        trailing = {
            SegmentedControl(row.options.map { it to it.label }, row.selected, { onUpdate(it.chosen) }, fillsWidth = false, isCompact = true)
        },
    )
}

@Composable
private fun WideChoiceRow(row: PlayerControlRow.Choice, onUpdate: (PlayerControlSettings) -> Unit) = Column {
    ListRow(row.title, subtitle = row.subtitle, showsChevron = false)
    Box(Modifier.padding(start = ArclightSpace.l, end = ArclightSpace.l, bottom = ArclightSpace.s)) {
        SegmentedControl(row.options.map { it to it.label }, row.selected, { onUpdate(it.chosen) }, isCompact = true)
    }
}
