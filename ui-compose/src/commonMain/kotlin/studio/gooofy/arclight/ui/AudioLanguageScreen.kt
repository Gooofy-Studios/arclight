package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun AudioLanguageScreen(viewModel: PlaybackSettingsViewModel, onBack: () -> Unit, contentPadding: PaddingValues) {
    val setting by viewModel.audioLanguage.collectAsStateWithLifecycle()
    val select = { language: AudioLanguage? -> viewModel.onAction(PlaybackSettingsAction.SelectAudioLanguage(language)) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).widthIn(max = SettingsMaxWidth),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
    ) {
        LargeTitle("Audio language", onBack = onBack)
        ListCard(Modifier.padding(horizontal = ArclightSpace.l)) {
            LanguageRow(setting.deviceOptionLabel, isSelected = setting.chosen == null) { select(null) }
            viewModel.languages.forEach { language ->
                ListDivider()
                LanguageRow(language.name, isSelected = setting.chosen == language) { select(language) }
            }
        }
    }
}

@Composable
private fun LanguageRow(title: String, isSelected: Boolean, onSelect: () -> Unit) {
    ListRow(title, showsChevron = false, onClick = onSelect, trailing = {
        if (isSelected) Icon(ArclightIcons.Check, contentDescription = "Selected", tint = ArclightTheme.colors.accent, modifier = Modifier.size(20.dp))
    })
}
