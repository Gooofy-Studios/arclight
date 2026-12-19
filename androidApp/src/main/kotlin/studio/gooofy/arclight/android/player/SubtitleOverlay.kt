package studio.gooofy.arclight.android.player

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.subtitlePreviewCue
import studio.gooofy.arclight.ui.components.SubtitleLayer
import kotlin.time.Duration.Companion.milliseconds

private val REFRESH_INTERVAL = 100.milliseconds

@Composable
fun SubtitleOverlay(ready: PlayerState.Ready, engine: PlaybackEngine, topInset: Dp, bottomInset: Dp, showsSample: Boolean = false) {
    var cues by remember { mutableStateOf(emptyList<SubtitleCue>()) }
    LaunchedEffect(ready.subtitles, ready.sync, engine) {
        while (true) {
            cues = ready.subtitleCuesAt(engine.playbackTime)
            delay(REFRESH_INTERVAL)
        }
    }
    val shown = if (cues.isEmpty() && showsSample) listOf(subtitlePreviewCue) else cues
    SubtitleLayer(shown, ready.subtitleStyle, topInset, bottomInset, Modifier.safeDrawingPadding())
}
