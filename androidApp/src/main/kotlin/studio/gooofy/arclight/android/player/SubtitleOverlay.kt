package studio.gooofy.arclight.android.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.gooofy.arclight.core.model.SubtitleColumn
import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.core.model.SubtitleRow
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.ui.components.SubtitleCaption
import kotlin.time.Duration.Companion.milliseconds

private val REFRESH_INTERVAL = 100.milliseconds

@Composable
fun SubtitleOverlay(ready: PlayerState.Ready, engine: PlaybackEngine, topInset: Dp, bottomInset: Dp) {
    var cues by remember { mutableStateOf(emptyList<SubtitleCue>()) }
    LaunchedEffect(ready.subtitles, ready.sync, engine) {
        while (true) {
            cues = ready.subtitleCuesAt(engine.playbackTime)
            delay(REFRESH_INTERVAL)
        }
    }
    val style = ready.subtitleStyle
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val lift = maxHeight * style.position.lift
        Box(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = topInset, bottom = bottomInset + lift)) {
            CaptionStack(cues, style, SubtitleRow.Top, Alignment.TopCenter)
            CaptionStack(cues, style, SubtitleRow.Middle, Alignment.Center)
            CaptionStack(cues, style, SubtitleRow.Bottom, Alignment.BottomCenter)
        }
    }
}

@Composable
private fun CaptionStack(cues: List<SubtitleCue>, style: SubtitleStyle, row: SubtitleRow, alignment: Alignment) {
    Box(Modifier.fillMaxSize(), contentAlignment = alignment) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            cues.filter { it.placement.row == row }.forEach { cue ->
                SubtitleCaption(cue, style, Modifier.fillMaxWidth().wrapContentWidth(cue.placement.column.alignment))
            }
        }
    }
}

private val SubtitleColumn.alignment: Alignment.Horizontal
    get() = when (this) {
        SubtitleColumn.Left -> Alignment.Start
        SubtitleColumn.Center -> Alignment.CenterHorizontally
        SubtitleColumn.Right -> Alignment.End
    }
