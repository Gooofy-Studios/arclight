package studio.gooofy.arclight.android.player

import androidx.compose.runtime.Composable
import studio.gooofy.arclight.features.playback.domain.SubtitleBackground
import studio.gooofy.arclight.features.playback.domain.SubtitleColor
import studio.gooofy.arclight.features.playback.domain.SubtitleOpacity
import studio.gooofy.arclight.features.playback.domain.SubtitlePosition
import studio.gooofy.arclight.features.playback.domain.SubtitleSize
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.ui.components.ColorSwatches
import studio.gooofy.arclight.ui.components.PanelOptionRow
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.components.SizeSlider
import studio.gooofy.arclight.ui.components.StepSlider

@Composable
fun SubtitleStylePanel(ready: PlayerState.Ready, isSheet: Boolean, onAction: (PlayerAction) -> Unit, close: () -> Unit) {
    val style = ready.subtitleStyle
    val select = { changed: SubtitleStyle -> onAction(PlayerAction.UpdateSubtitleStyle(changed)) }
    PlayerPanel("Subtitle style", isSheet, close) {
        PanelSectionHeader("Text")
        PanelControlRow("Size") {
            SizeSlider(SubtitleSize.entries, style.size) { select(style.copy(size = it)) }
        }
        PanelControlRow("Color") {
            ColorSwatches(SubtitleColor.entries, style.color, { it.rgb }, { it.label }) { select(style.copy(color = it)) }
        }
        PanelSectionHeader("Background")
        PanelControlRow("Style") {
            SegmentedControl(
                SubtitleBackground.entries.map { it to it.label },
                style.background,
                { select(style.copy(background = it)) },
                fillsWidth = false,
                isCompact = true,
            )
        }
        if (style.background == SubtitleBackground.Box) {
            PanelControlRow("Opacity") {
                StepSlider(SubtitleOpacity.options, style.boxOpacity, "Opacity", { it.label }) { select(style.copy(boxOpacity = it)) }
            }
        }
        PanelSectionHeader("Position")
        SubtitlePosition.entries.forEach { position ->
            PanelOptionRow(position.label, isSelected = position == style.position, onClick = { select(style.copy(position = position)) })
        }
    }
}
