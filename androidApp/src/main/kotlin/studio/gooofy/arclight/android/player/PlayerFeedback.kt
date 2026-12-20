package studio.gooofy.arclight.android.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.playback.presentation.SwipeSeek
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme
import kotlin.math.roundToInt

private val FeedbackFill = Color.Black.copy(alpha = 0.5f)
private val FeedbackEdgeInset = 54.dp
private val LevelTrackWidth = 6.dp
private const val FULL_LEVEL = 1.005f

sealed interface PlayerFeedback {
    val isTransient: Boolean get() = true

    data class Seek(val side: ScreenSide, val seconds: Int) : PlayerFeedback
    data class Level(val side: ScreenSide, val value: Float, val limit: Float) : PlayerFeedback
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
            is PlayerFeedback.Level -> LevelFeedback(feedback, Modifier.align(feedback.side.alignment).padding(horizontal = FeedbackEdgeInset)) {
                onSetLevel(feedback.side, it)
            }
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
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(64.dp).background(Color.White.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(if (isForward) ArclightIcons.SkipAhead else ArclightIcons.SkipBack, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
        }
        Text("${if (isForward) "+" else "−"}${feedback.seconds} s", style = ArclightTheme.typography.bodyStrong.copy(fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun LevelFeedback(feedback: PlayerFeedback.Level, modifier: Modifier, onSetLevel: (Float) -> Unit) {
    val isBrightness = feedback.side.adjustsBrightness
    Column(
        modifier
            .width(46.dp)
            .fillMaxHeight(0.55f)
            .background(FeedbackFill, CircleShape)
            .padding(vertical = ArclightSpace.s)
            .semantics {
                contentDescription = if (isBrightness) "Brightness" else "Volume"
                stateDescription = "${(feedback.value * 100).toInt()} percent"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("${(feedback.value * 100).roundToInt()}%", style = ArclightTheme.typography.caption.copy(fontFeatureSettings = "tnum"), color = Color.White)
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(feedback.limit) { detectLevelTouches { onSetLevel(it * feedback.limit) } },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxHeight().width(LevelTrackWidth).background(Color.White.copy(alpha = 0.22f), CircleShape), contentAlignment = Alignment.BottomCenter) {
                val fill = if (feedback.value > FULL_LEVEL) ArclightTheme.colors.accent else Color.White
                Box(Modifier.fillMaxWidth().fillMaxHeight(feedback.value / feedback.limit).background(fill, CircleShape))
            }
        }
        Icon(if (isBrightness) ArclightIcons.Sun else ArclightIcons.Audio, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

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
