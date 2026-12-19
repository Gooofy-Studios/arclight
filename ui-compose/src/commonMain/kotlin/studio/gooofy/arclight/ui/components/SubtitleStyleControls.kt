package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import studio.gooofy.arclight.features.playback.domain.SubtitlePosition
import studio.gooofy.arclight.features.playback.domain.SubtitleSize
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val SliderWidth = 120.dp
private val SliderTrack = 6.dp
private val SliderKnob = 24.dp
private val SliderNotch = 4.dp
private val PositionLabelWidth = 44.dp

@Composable
fun SizeSlider(sizes: List<SubtitleSize>, selected: SubtitleSize, onSelect: (SubtitleSize) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        SliderLetter(12)
        StepSlider(sizes, selected, "Size", { it.label }, onSelect)
        SliderLetter(19)
    }
}

@Composable
fun PositionSlider(selected: SubtitlePosition, onSelect: (SubtitlePosition) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        StepSlider(SubtitlePosition.options, selected, "Position", { it.label }, onSelect)
        Text(
            selected.label,
            Modifier.width(PositionLabelWidth).clearAndSetSemantics {},
            style = ArclightTheme.typography.body.copy(fontSize = 13.sp),
            color = ArclightTheme.colors.muted,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun SliderLetter(size: Int) {
    Text("A", style = ArclightTheme.typography.body.copy(fontSize = size.sp), color = ArclightTheme.colors.muted)
}

@Composable
fun <T> StepSlider(steps: List<T>, selected: T, label: String, valueLabel: (T) -> String, onSelect: (T) -> Unit) {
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
fun <T> ColorSwatches(options: List<T>, selected: T, rgb: (T) -> Int, label: (T) -> String, onSelect: (T) -> Unit) {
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
