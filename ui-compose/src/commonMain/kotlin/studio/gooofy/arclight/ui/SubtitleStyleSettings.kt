package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.features.playback.presentation.subtitlePreviewCue
import studio.gooofy.arclight.ui.components.FieldLabel
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.MenuOption
import studio.gooofy.arclight.ui.components.OptionMenu
import studio.gooofy.arclight.ui.components.SubtitleCaption
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val PREVIEW_ASPECT = 16f / 9f

@Composable
internal fun SubtitleStyleSettings(style: SubtitleStyle, playback: PlaybackSettingsViewModel) {
    val select = { changed: SubtitleStyle -> playback.onAction(PlaybackSettingsAction.SelectSubtitleStyle(changed)) }
    Column(Modifier.padding(horizontal = ArclightSpace.l)) {
        FieldLabel("Subtitles")
        SubtitlePreview(style)
        ListCard(Modifier.padding(top = ArclightSpace.xs)) {
            StyleRow("Size", playback.subtitleSizes, style.size, { it.label }) { select(style.copy(size = it)) }
            ListDivider()
            StyleRow("Color", playback.subtitleColors, style.color, { it.label }) { select(style.copy(color = it)) }
            ListDivider()
            StyleRow("Background", playback.subtitleBackgrounds, style.background, { it.label }) { select(style.copy(background = it)) }
            ListDivider()
            StyleRow("Position", playback.subtitlePositions, style.position, { it.label }) { select(style.copy(position = it)) }
        }
    }
}

@Composable
private fun <T> StyleRow(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    OptionMenu(options.map { MenuOption(it, label(it)) }, selected, onSelect) { open ->
        ListRow(title, value = label(selected), onClick = open)
    }
}

@Composable
private fun SubtitlePreview(style: SubtitleStyle) {
    val colors = ArclightTheme.colors
    val shape = RoundedCornerShape(ArclightRadius.l)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .aspectRatio(PREVIEW_ASPECT)
            .clip(shape)
            .background(Brush.linearGradient(listOf(colors.accent, colors.muted)))
            .border(1.dp, colors.line, shape),
    ) {
        SubtitleCaption(
            subtitlePreviewCue,
            style,
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = ArclightSpace.m + maxHeight * style.position.lift)
                .wrapContentSize(),
        )
    }
}
