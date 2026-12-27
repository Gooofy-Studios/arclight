package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import studio.gooofy.arclight.ui.theme.ArclightControl
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val PanelMaxWidth = 340.dp
private val PanelMinHeight = 150.dp
private val PanelMarkHeight = 22.dp
private val EdgeShift = 4.dp
private const val EDGE_ALPHA = 0.55f
private const val SHAKE_MILLIS = 420
private const val TUNING_TICKS = 18
private val TuningWidth = 140.dp

@Composable
fun StatePanel(modifier: Modifier = Modifier, shakes: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val colors = ArclightTheme.colors
    val shake = remember { Animatable(0f) }
    val reducesMotion = LocalReducesMotion.current
    LaunchedEffect(shakes) {
        if (shakes && !reducesMotion) shake.animateTo(0f, shakeKeyframes)
    }
    val shape = RoundedCornerShape(ArclightRadius.xl)
    Box(
        modifier
            .widthIn(max = PanelMaxWidth)
            .fillMaxWidth()
            .heightIn(min = PanelMinHeight)
            .graphicsLayer { translationX = shake.value * EdgeShift.toPx() * 2 }
            .drawBehind {
                if (shake.value == 0f) return@drawBehind
                val shift = EdgeShift.toPx()
                val corner = CornerRadius(ArclightRadius.xl.toPx())
                drawRoundRect(colors.glitchWarm.copy(alpha = EDGE_ALPHA), Offset(-shift, 0f), size, corner)
                drawRoundRect(colors.glitchCool.copy(alpha = EDGE_ALPHA), Offset(shift, 0f), size, corner)
            }
            .clip(shape)
            .background(colors.surface),
    ) {
        Column(
            Modifier.align(Alignment.Center).padding(ArclightSpace.l).idleTear(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.xxs),
        ) {
            ArclightMark(Modifier.padding(bottom = ArclightSpace.xs), height = PanelMarkHeight)
            content()
        }
    }
}

private val shakeKeyframes = keyframes {
    durationMillis = SHAKE_MILLIS
    1f at 60
    -0.75f at 140
    0.5f at 220
    -0.25f at 300
}

@Composable
fun ErrorCard(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
        StatePanel(shakes = true) {
            Text(message, style = ArclightTheme.typography.bodyStrong, color = ArclightTheme.colors.text, textAlign = TextAlign.Center)
        }
        onRetry?.let { ArclightButton("Try again", onClick = it, style = ButtonStyle.Secondary, isCompact = true) }
    }
}

@Composable
fun OffTheAirCard(
    title: String,
    notice: String,
    retryLabel: String,
    tuningLabel: String,
    isTuning: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StatePanel(modifier.fillMaxWidth().wrapContentWidth()) {
        Text(title, style = ArclightTheme.typography.title, color = ArclightTheme.colors.text)
        Text(notice, style = ArclightTheme.typography.caption, color = ArclightTheme.colors.muted, textAlign = TextAlign.Center)
        Box(Modifier.padding(top = ArclightSpace.xs).height(ArclightControl.iconButton), contentAlignment = Alignment.Center) {
            if (isTuning) {
                Tuning(tuningLabel)
            } else {
                ArclightButton(retryLabel, onClick = onRetry, style = ButtonStyle.Secondary, isCompact = true)
            }
        }
    }
}

@Composable
private fun Tuning(label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ArclightSpace.xxs)) {
        SweepingDial(TUNING_TICKS, Modifier.width(TuningWidth))
        Text(
            label.uppercase(),
            style = ArclightTheme.typography.caption.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.2.em),
            color = ArclightTheme.colors.accent,
        )
    }
}
