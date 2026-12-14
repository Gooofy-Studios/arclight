package studio.gooofy.arclight.android.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val SKIP_SECONDS = 10.0
private const val SCRIM_ALPHA = 0.4f

@Composable
fun PlayerControls(engine: PlaybackEngine, onInteract: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA))) {
        if (engine.isLoading) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        } else {
            Transport(engine, onInteract, Modifier.align(Alignment.Center))
        }
        Timeline(
            engine,
            onInteract,
            Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp),
        )
    }
}

@Composable
private fun Transport(engine: PlaybackEngine, onInteract: () -> Unit, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(56.dp), verticalAlignment = Alignment.CenterVertically) {
        ControlButton(Icons.Filled.Replay10, "Back 10 seconds", 32.dp, onInteract) { engine.seek(engine.currentTime - SKIP_SECONDS) }
        ControlButton(
            if (engine.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            if (engine.isPlaying) "Pause" else "Play",
            48.dp,
            onInteract,
            engine::togglePlayback,
        )
        ControlButton(Icons.Filled.Forward10, "Forward 10 seconds", 32.dp, onInteract) { engine.seek(engine.currentTime + SKIP_SECONDS) }
    }
}

@Composable
private fun Timeline(engine: PlaybackEngine, onInteract: () -> Unit, modifier: Modifier) {
    var scrubTime by remember { mutableStateOf<Double?>(null) }
    val displayedTime = scrubTime ?: engine.currentTime
    Column(modifier.fillMaxWidth()) {
        Slider(
            value = displayedTime.toFloat(),
            onValueChange = {
                scrubTime = it.toDouble()
                onInteract()
            },
            onValueChangeFinished = {
                scrubTime?.let(engine::seek)
                scrubTime = null
                onInteract()
            },
            valueRange = 0f..engine.duration.coerceAtLeast(1.0).toFloat(),
            enabled = !engine.isLoading,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TimeLabel(timestamp(displayedTime))
            TimeLabel("-" + timestamp((engine.duration - displayedTime).coerceAtLeast(0.0)))
        }
    }
}

@Composable
private fun ControlButton(icon: ImageVector, description: String, size: Dp, onInteract: () -> Unit, action: () -> Unit) {
    IconButton(
        onClick = {
            action()
            onInteract()
        },
        modifier = Modifier.size(size + 16.dp),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(size))
    }
}

@Composable
private fun TimeLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace))
}

private fun timestamp(seconds: Double): String {
    val total = seconds.toLong()
    val hours = total / 3600
    val minutes = total % 3600 / 60
    val secs = total % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, secs) else "%d:%02d".format(minutes, secs)
}
