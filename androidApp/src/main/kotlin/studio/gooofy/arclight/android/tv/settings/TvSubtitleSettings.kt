package studio.gooofy.arclight.android.tv.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.android.tv.TvOptionRow
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.domain.SubtitleBackground
import studio.gooofy.arclight.features.playback.domain.SubtitleLanguageSetting
import studio.gooofy.arclight.features.playback.domain.SubtitlePosition
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.SUBTITLES_OFF_LABEL
import studio.gooofy.arclight.features.playback.presentation.SUBTITLE_IMAGE_NOTE
import studio.gooofy.arclight.features.playback.presentation.SUBTITLE_LANGUAGE_NOTE
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.features.playback.presentation.timingDetail
import studio.gooofy.arclight.ui.SubtitleScreenPreview
import studio.gooofy.arclight.ui.theme.ArclightDarkTheme
import studio.gooofy.arclight.ui.theme.ArclightRadius

private val PreviewWidth = 300.dp

@Composable
fun TvSubtitleSettings(viewModel: PlaybackSettingsViewModel) {
    val style by viewModel.subtitleStyle.collectAsStateWithLifecycle()
    val scene by viewModel.previewBackground.collectAsStateWithLifecycle()
    val select = { changed: SubtitleStyle -> viewModel.onAction(PlaybackSettingsAction.SelectSubtitleStyle(changed)) }
    val preview: @Composable ColumnScope.() -> Unit = {
        ArclightDarkTheme {
            SubtitleScreenPreview(style, scene, Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp).width(PreviewWidth).clip(RoundedCornerShape(ArclightRadius.s)))
        }
    }
    SettingsPage("Subtitles", preview) {
        SettingsGroup("Style", "Press left or right to change a setting. $SUBTITLE_IMAGE_NOTE") {
            StyleRow("Size", viewModel.subtitleSizes, style.size, { it.label }) { select(style.copy(size = it)) }
            StyleRow("Color", viewModel.subtitleColors, style.color, { it.label }) { select(style.copy(color = it)) }
            StyleRow("Background", viewModel.subtitleBackgrounds, style.background, { it.label }) { select(style.copy(background = it)) }
            if (style.background == SubtitleBackground.Box) {
                StyleRow("Opacity", viewModel.subtitleOpacities, style.boxOpacity, { it.label }) { select(style.copy(boxOpacity = it)) }
            }
            StyleRow("Position", SubtitlePosition.options, style.position, { it.label }) { select(style.copy(position = it)) }
            StyleRow("Preview background", viewModel.previewBackgrounds, scene, { it.label.removeSuffix(" preview background") }) { viewModel.onAction(PlaybackSettingsAction.SelectPreviewBackground(it)) }
        }
        SubtitleLanguageGroup(viewModel)
    }
}

@Composable
private fun <T> StyleRow(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) =
    TvOptionRow(title, options, selected, label, Modifier.remembersFocus(title), container = Color.Transparent, minHeight = RowHeight, onSelect = onSelect)

@Composable
private fun SubtitleLanguageGroup(viewModel: PlaybackSettingsViewModel) {
    val setting by viewModel.subtitleLanguage.collectAsStateWithLifecycle()
    val select = { changed: SubtitleLanguageSetting -> viewModel.onAction(PlaybackSettingsAction.SelectSubtitleLanguage(changed)) }
    SettingsGroup("Language", SUBTITLE_LANGUAGE_NOTE) {
        ChoiceRow("Subtitle language", listOf<AudioLanguage?>(null) + viewModel.languages, setting.language, { it?.name ?: SUBTITLES_OFF_LABEL }) { select(setting.copy(language = it)) }
        if (setting.language != null) {
            ChoiceRow("Show", viewModel.subtitleTimings, setting.timing, { it.label }, setting.timingDetail) { select(setting.copy(timing = it)) }
        }
    }
}
