package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.deviceOptionLabel
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun AudioLanguageScreen(viewModel: PlaybackSettingsViewModel, onBack: () -> Unit, contentPadding: PaddingValues) {
    val setting by viewModel.audioLanguage.collectAsStateWithLifecycle()
    val select = { language: AudioLanguage? -> viewModel.onAction(PlaybackSettingsAction.SelectAudioLanguage(language)) }
    SettingsPage("Audio language", onBack, contentPadding) {
        SettingsGroup {
            LanguageRow(setting.deviceOptionLabel, isSelected = setting.chosen == null) { select(null) }
            viewModel.languages.forEach { language ->
                ListDivider()
                LanguageRow(language.name, isSelected = setting.chosen == language) { select(language) }
            }
        }
    }
}

@Composable
internal fun LanguageRow(title: String, isSelected: Boolean, onSelect: () -> Unit) {
    ListRow(title, showsChevron = false, onClick = onSelect, trailing = {
        if (isSelected) Icon(ArclightIcons.Check, contentDescription = "Selected", tint = ArclightTheme.colors.accent, modifier = Modifier.size(20.dp))
    })
}
