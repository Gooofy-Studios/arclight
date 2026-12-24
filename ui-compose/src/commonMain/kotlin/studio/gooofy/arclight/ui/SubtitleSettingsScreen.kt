package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.playback.domain.SubtitleBackground
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.SUBTITLE_IMAGE_NOTE
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.ui.components.ColorSwatches
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.PositionSlider
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.components.SizeSlider
import studio.gooofy.arclight.ui.components.StepSlider

@Composable
fun SubtitleSettingsScreen(
    playback: PlaybackSettingsViewModel,
    onBack: () -> Unit,
    onOpenLanguage: () -> Unit,
    contentPadding: PaddingValues,
) {
    val style by playback.subtitleStyle.collectAsStateWithLifecycle()
    val guides by playback.frameGuides.collectAsStateWithLifecycle()
    val previewBackground by playback.previewBackground.collectAsStateWithLifecycle()
    val select = { changed: SubtitleStyle -> playback.onAction(PlaybackSettingsAction.SelectSubtitleStyle(changed)) }
    SettingsPage("Subtitles", onBack, contentPadding) {
        SubtitlePreviews(
            style,
            guides,
            onToggle = { playback.onAction(PlaybackSettingsAction.ToggleFrameGuide(it)) },
            scene = previewBackground,
            onScene = { playback.onAction(PlaybackSettingsAction.SelectPreviewBackground(it)) },
        )
        SettingsGroup { SubtitleLanguageRow(playback, onOpenLanguage) }
        SettingsGroup(header = "Text") {
            ListRow("Size", showsChevron = false, trailing = {
                SizeSlider(playback.subtitleSizes, style.size) { select(style.copy(size = it)) }
            })
            ListDivider()
            ListRow("Color", showsChevron = false, trailing = {
                ColorSwatches(playback.subtitleColors, style.color, { it.rgb }, { it.label }) { select(style.copy(color = it)) }
            })
        }
        SettingsGroup(header = "Background") {
            ListRow("Style", showsChevron = false, trailing = {
                SegmentedControl(
                    playback.subtitleBackgrounds.map { it to it.label },
                    style.background,
                    { select(style.copy(background = it)) },
                    fillsWidth = false,
                    isCompact = true,
                )
            })
            if (style.background == SubtitleBackground.Box) {
                ListDivider()
                ListRow("Opacity", showsChevron = false, trailing = {
                    StepSlider(playback.subtitleOpacities, style.boxOpacity, "Opacity", { it.label }) { select(style.copy(boxOpacity = it)) }
                })
            }
        }
        SettingsGroup(footer = SUBTITLE_IMAGE_NOTE) {
            ListRow("Position", showsChevron = false, trailing = {
                PositionSlider(style.position) { select(style.copy(position = it)) }
            })
        }
    }
}
