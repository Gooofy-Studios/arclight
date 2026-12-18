package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import studio.gooofy.arclight.ui.components.SubtitleInsets
import studio.gooofy.arclight.ui.components.SubtitleLayer
import studio.gooofy.arclight.features.playback.domain.SubtitleBackground
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import studio.gooofy.arclight.features.playback.domain.SubtitleSize
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.SUBTITLE_IMAGE_NOTE
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.features.playback.presentation.subtitlePreviewCue
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.PickerOption
import studio.gooofy.arclight.ui.components.PickerSheet
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val POSITION_TITLE = "Position"

@Composable
fun SubtitleSettingsScreen(
    playback: PlaybackSettingsViewModel,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val style by playback.subtitleStyle.collectAsStateWithLifecycle()
    var picksPosition by remember { mutableStateOf(false) }
    val select = { changed: SubtitleStyle -> playback.onAction(PlaybackSettingsAction.SelectSubtitleStyle(changed)) }
    SettingsPage("Subtitles", onBack, contentPadding) {
        SubtitlePreview(style)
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
            ListRow(POSITION_TITLE, value = style.position.label, onClick = { picksPosition = true })
        }
    }
    if (picksPosition) {
        val positions = playback.subtitlePositions
        PickerSheet(
            POSITION_TITLE,
            positions.map { PickerOption(it.label, isSelected = it == style.position) },
            onDismiss = { picksPosition = false },
        ) { index ->
            select(style.copy(position = positions[index]))
            picksPosition = false
        }
    }
}

private val SliderWidth = 120.dp
private val SliderTrack = 6.dp
private val SliderKnob = 24.dp
private val SliderNotch = 4.dp

@Composable
private fun SizeSlider(sizes: List<SubtitleSize>, selected: SubtitleSize, onSelect: (SubtitleSize) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        SliderLetter(12)
        StepSlider(sizes, selected, "Size", { it.label }, onSelect)
        SliderLetter(19)
    }
}

@Composable
private fun SliderLetter(size: Int) {
    Text("A", style = ArclightTheme.typography.body.copy(fontSize = size.sp), color = ArclightTheme.colors.muted)
}

@Composable
private fun <T> StepSlider(steps: List<T>, selected: T, label: String, valueLabel: (T) -> String, onSelect: (T) -> Unit) {
    val colors = ArclightTheme.colors
    val index = steps.indexOf(selected).coerceAtLeast(0)
    val fraction = if (steps.size > 1) index.toFloat() / (steps.size - 1) else 0f
    val knobOffset = (SliderWidth - SliderKnob) * fraction
    fun selectAt(x: Float, width: Float, knob: Float) {
        if (steps.size < 2) return
        val travel = (x - knob / 2) / (width - knob)
        val step = (travel.coerceIn(0f, 1f) * (steps.size - 1)).roundToInt()
        if (steps[step] != selected) onSelect(steps[step])
    }
    Box(
        Modifier
            .width(SliderWidth)
            .height(SliderKnob)
            .semantics {
                contentDescription = label
                stateDescription = valueLabel(selected)
            }
            .pointerInput(steps, selected) {
                detectTapGestures { selectAt(it.x, size.width.toFloat(), SliderKnob.toPx()) }
            }
            .pointerInput(steps, selected) {
                detectDragGestures { change, _ -> selectAt(change.position.x, size.width.toFloat(), SliderKnob.toPx()) }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(SliderTrack).background(colors.raised, CircleShape))
        Box(Modifier.width(knobOffset + SliderKnob / 2).height(SliderTrack).background(colors.accent, CircleShape))
        steps.indices.forEach { step ->
            val notchFraction = if (steps.size > 1) step.toFloat() / (steps.size - 1) else 0f
            Box(
                Modifier
                    .offset(x = SliderKnob / 2 + (SliderWidth - SliderKnob) * notchFraction - SliderNotch / 2)
                    .size(SliderNotch)
                    .background(if (step <= index) colors.onAccent else colors.muted, CircleShape),
            )
        }
        Box(
            Modifier
                .offset(x = knobOffset)
                .size(SliderKnob)
                .shadow(3.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

@Composable
private fun <T> ColorSwatches(options: List<T>, selected: T, rgb: (T) -> Int, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { option -> ColorSwatch(Color(0xFF000000 or rgb(option).toLong()), label(option), option == selected) { onSelect(option) } }
    }
}

@Composable
private fun ColorSwatch(color: Color, label: String, isSelected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .border(2.dp, if (isSelected) ArclightTheme.colors.accent else Color.Transparent, CircleShape)
            .padding(4.dp)
            .size(28.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription = label
                selected = isSelected
            },
    )
}

private val PreviewRadius = 24.dp

@Composable
private fun SubtitlePreview(style: SubtitleStyle) {
    var scene by remember { mutableStateOf(PreviewScene.White) }
    Box {
        PreviewScreen(style, scene)
        PreviewSceneToggle(scene, { scene = it }, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun PreviewSceneToggle(scene: PreviewScene, onSelect: (PreviewScene) -> Unit, modifier: Modifier) {
    Box(
        modifier
            .padding(ArclightSpace.s)
            .background(ArclightTheme.colors.surface.copy(alpha = 0.85f), CircleShape)
            .padding(ArclightSpace.xxs),
    ) {
        ColorSwatches(PreviewScene.entries, scene, { it.rgb }, { it.label }, onSelect)
    }
}

private enum class PreviewScene(val rgb: Int, val label: String) {
    White(0xFFFFFF, "White preview background"),
    Black(0x000000, "Black preview background"),
}

@Composable
private fun PreviewScreen(style: SubtitleStyle, scene: PreviewScene) {
    val screen = playerScreenShape()
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .aspectRatio(screen.width / screen.height)
            .clip(RoundedCornerShape(PreviewRadius))
            .background(Color(0xFF000000 or scene.rgb.toLong())),
    ) {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density * (maxWidth / screen.width), density.fontScale)) {
            SubtitleLayer(
                listOf(subtitlePreviewCue),
                style,
                SubtitleInsets.Resting,
                SubtitleInsets.Resting,
                Modifier.padding(horizontal = screen.sideInset),
            )
        }
    }
}

private class PlayerScreenShape(val width: Dp, val height: Dp, val sideInset: Dp)

@Composable
private fun playerScreenShape(): PlayerScreenShape {
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val cutout = WindowInsets.displayCutout
    return with(density) {
        val isPortrait = window.height > window.width
        val sideInset = if (isPortrait) cutout.getTop(this) else maxOf(cutout.getLeft(this, LayoutDirection.Ltr), cutout.getRight(this, LayoutDirection.Ltr))
        PlayerScreenShape(maxOf(window.width, window.height).toDp(), minOf(window.width, window.height).toDp(), sideInset.toDp())
    }
}
