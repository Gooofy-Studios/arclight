package studio.gooofy.arclight.android.player

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import kotlinx.coroutines.delay
import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.subtitlePreviewCue
import studio.gooofy.arclight.ui.components.SubtitleInsets
import studio.gooofy.arclight.ui.components.SubtitleLayer
import studio.gooofy.arclight.ui.components.bottomInset
import kotlin.time.Duration.Companion.milliseconds

private val REFRESH_INTERVAL = 100.milliseconds

@Composable
fun SubtitleOverlay(ready: PlayerState.Ready, engine: PlaybackEngine, screen: DpSize, showsSample: Boolean = false) {
    var cues by remember { mutableStateOf(emptyList<SubtitleCue>()) }
    LaunchedEffect(ready.subtitles, ready.sync, engine) {
        while (true) {
            cues = ready.subtitleCuesAt(engine.playbackTime)
            delay(REFRESH_INTERVAL)
        }
    }
    val shown = if (cues.isEmpty() && showsSample) listOf(subtitlePreviewCue) else cues
    val cutout = WindowInsets.displayCutout
    val bottomInset = ready.subtitleStyle.position.bottomInset(screen, with(LocalDensity.current) { cutout.getBottom(this).toDp() })
    SubtitleLayer(shown, ready.subtitleStyle, SubtitleInsets.Resting, bottomInset, Modifier.windowInsetsPadding(cutout))
}
