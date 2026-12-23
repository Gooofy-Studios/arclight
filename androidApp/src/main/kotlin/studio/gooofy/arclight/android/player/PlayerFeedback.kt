package studio.gooofy.arclight.android.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.playback.presentation.SwipeSeek
import studio.gooofy.arclight.ui.components.RingLabel
import studio.gooofy.arclight.ui.components.drawGlow
import studio.gooofy.arclight.ui.components.drawRoundRect
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme
import kotlin.math.roundToInt

private val FeedbackFill = Color.Black.copy(alpha = 0.5f)
private val FeedbackEdgeInset = 54.dp
private val LevelEdgeInset = 84.dp
private const val FULL_LEVEL = 1.005f
private val SeekRingSize = 64.dp
private const val SEEK_RING_ARC = 0.25f

sealed interface PlayerFeedback {
    val isTransient: Boolean get() = true

    data class Seek(val side: ScreenSide, val seconds: Int) : PlayerFeedback
    data class Level(val side: ScreenSide, val value: Float, val limit: Float) : PlayerFeedback
    data class Volume(val value: Float) : PlayerFeedback
    data class Fit(val label: String) : PlayerFeedback
    data class Scrub(val start: Double, val target: Double) : PlayerFeedback {
        override val isTransient: Boolean get() = false
    }
    data class Fast(val label: String) : PlayerFeedback {
        override val isTransient: Boolean get() = false
    }
}

@Composable
fun PlayerFeedbackView(feedback: PlayerFeedback, onSetLevel: (ScreenSide, Float) -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        when (feedback) {
            is PlayerFeedback.Seek -> SeekFeedback(feedback, Modifier.align(feedback.side.alignment).padding(horizontal = FeedbackEdgeInset * 2))
            is PlayerFeedback.Level -> LevelFeedback(feedback, Modifier.align(feedback.side.alignment).padding(horizontal = LevelEdgeInset)) {
                onSetLevel(feedback.side, it)
            }
            is PlayerFeedback.Volume -> FeedbackPill(percentLabel(feedback.value), ArclightIcons.Audio, Modifier.align(Alignment.TopCenter).padding(top = ArclightSpace.l))
            is PlayerFeedback.Fit -> FeedbackPill(feedback.label, null, Modifier.align(Alignment.TopCenter).padding(top = ArclightSpace.l))
            is PlayerFeedback.Scrub -> FeedbackPill(
                playbackTimestamp(feedback.target),
                null,
                Modifier.align(Alignment.TopCenter).padding(top = ArclightSpace.l),
                detail = SwipeSeek.deltaLabel(feedback.target - feedback.start),
            )
            is PlayerFeedback.Fast -> FeedbackPill(feedback.label, ArclightIcons.Play, Modifier.align(Alignment.TopCenter).padding(top = ArclightSpace.l))
        }
    }
}

@Composable
private fun SeekFeedback(feedback: PlayerFeedback.Seek, modifier: Modifier) {
    val isForward = feedback.side == ScreenSide.Trailing
    RingLabel(skipLabel(feedback.seconds, isForward), modifier.size(SeekRingSize), progress = SEEK_RING_ARC, textStyle = ArclightTheme.typography.bodyStrong)
}

@Composable
private fun LevelFeedback(feedback: PlayerFeedback.Level, modifier: Modifier, onSetLevel: (Float) -> Unit) {
    val isBrightness = feedback.side.adjustsBrightness
    Column(
        modifier.semantics {
            contentDescription = if (isBrightness) "Brightness" else "Volume"
            stateDescription = "${(feedback.value * 100).roundToInt()} percent"
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs),
    ) {
        Icon(if (isBrightness) ArclightIcons.Sun else ArclightIcons.Audio, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        LevelBands(
            lit = feedback.value / feedback.limit,
            boosted = if (feedback.limit > FULL_LEVEL) 1f / feedback.limit else 1f,
            modifier = Modifier
                .size(BandWidth, BandHeight * BAND_COUNT + BandGap * (BAND_COUNT - 1))
                .pointerInput(feedback.limit) { detectLevelTouches { onSetLevel(it * feedback.limit) } },
        )
        Text(percentLabel(feedback.value), style = ArclightTheme.typography.caption.copy(fontFeatureSettings = "tnum"), color = Color.White)
    }
}

private fun percentLabel(value: Float) = "${(value * 100).roundToInt()}%"

@Composable
private fun LevelBands(lit: Float, boosted: Float, modifier: Modifier) {
    val colors = ArclightTheme.colors
    val unlit = colors.text.copy(alpha = UNLIT_ALPHA)
    Canvas(modifier) {
        val height = BandHeight.toPx()
        val step = height + BandGap.toPx()
        val corner = CornerRadius(BandCorner.toPx())
        for (band in 0 until BAND_COUNT) {
            val share = (band + 1f) / BAND_COUNT
            val top = size.height - height - band * step
            if (share > lit + BAND_ROUNDING) {
                drawRoundRect(unlit, Offset(0f, top), Size(size.width, height), corner)
                continue
            }
            val color = if (share > boosted + BAND_ROUNDING) colors.accent else colors.accentBright
            drawGlow(colors.ringGlow, BandBlur.toPx()) { drawRoundRect(Rect(0f, top, size.width, top + height), corner.x, it) }
            drawRoundRect(color, Offset(0f, top), Size(size.width, height), corner)
        }
    }
}

private const val BAND_COUNT = 11
private val BandWidth = 28.dp
private val BandHeight = 7.dp
private val BandGap = 5.dp
private val BandCorner = 2.dp
private val BandBlur = 2.dp
private const val UNLIT_ALPHA = 0.13f
private const val BAND_ROUNDING = 0.001f

@Composable
private fun FeedbackPill(text: String, icon: ImageVector?, modifier: Modifier, detail: String? = null) {
    Row(
        modifier.background(FeedbackFill, CircleShape).padding(horizontal = ArclightSpace.m, vertical = ArclightSpace.xs),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = ArclightTheme.typography.bodyStrong.copy(fontFeatureSettings = "tnum"))
        detail?.let { Text(it, style = ArclightTheme.typography.secondary.copy(fontFeatureSettings = "tnum"), color = Color.White.copy(alpha = 0.75f)) }
        icon?.let { Icon(it, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp)) }
    }
}

private suspend fun PointerInputScope.detectLevelTouches(onLevel: (Float) -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        onLevel(1f - down.position.y / size.height)
        do {
            val event = awaitPointerEvent()
            event.changes.forEach {
                it.consume()
                onLevel(1f - it.position.y / size.height)
            }
        } while (event.changes.any { it.pressed })
    }
}

private val ScreenSide.alignment: Alignment
    get() = if (this == ScreenSide.Leading) Alignment.CenterStart else Alignment.CenterEnd
