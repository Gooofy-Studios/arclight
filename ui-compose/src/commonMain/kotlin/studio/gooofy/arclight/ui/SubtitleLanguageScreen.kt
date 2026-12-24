package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.playback.domain.SubtitleLanguageSetting
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.SUBTITLES_OFF_LABEL
import studio.gooofy.arclight.features.playback.presentation.SUBTITLE_LANGUAGE_NOTE
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.features.playback.presentation.timingDetail
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage

private const val TITLE = "Subtitle language"

@Composable
fun SubtitleLanguageRow(playback: PlaybackSettingsViewModel, onOpen: () -> Unit) {
    val setting by playback.subtitleLanguage.collectAsStateWithLifecycle()
    ListRow(TITLE, value = setting.label, onClick = onOpen)
}

@Composable
fun SubtitleLanguageScreen(viewModel: PlaybackSettingsViewModel, onBack: () -> Unit, contentPadding: PaddingValues) {
    val setting by viewModel.subtitleLanguage.collectAsStateWithLifecycle()
    val select = { changed: SubtitleLanguageSetting -> viewModel.onAction(PlaybackSettingsAction.SelectSubtitleLanguage(changed)) }
    SettingsPage(TITLE, onBack, contentPadding) {
        if (setting.language != null) SettingsGroup {
            ListRow("Show", subtitle = setting.timingDetail, showsChevron = false, trailing = {
                SegmentedControl(
                    viewModel.subtitleTimings.map { it to it.label },
                    setting.timing,
                    { select(setting.copy(timing = it)) },
                    fillsWidth = false,
                    isCompact = true,
                )
            })
        }
        SettingsGroup(footer = SUBTITLE_LANGUAGE_NOTE) {
            LanguageRow(SUBTITLES_OFF_LABEL, isSelected = setting.language == null) { select(setting.copy(language = null)) }
            viewModel.languages.forEach { language ->
                ListDivider()
                LanguageRow(language.name, isSelected = setting.language == language) { select(setting.copy(language = language)) }
            }
        }
    }
}
