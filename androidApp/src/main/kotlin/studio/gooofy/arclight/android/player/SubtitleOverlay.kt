package studio.gooofy.arclight.android.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.gooofy.arclight.features.playback.presentation.SubtitleState
import kotlin.time.Duration.Companion.milliseconds

private val REFRESH_INTERVAL = 100.milliseconds
private const val BACKGROUND_ALPHA = 0.5f

@Composable
fun SubtitleOverlay(subtitles: SubtitleState, engine: PlaybackEngine, bottomInset: Dp) {
    var text by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(subtitles, engine) {
        while (true) {
            text = subtitles.textAt(engine.playbackTime)
            delay(REFRESH_INTERVAL)
        }
    }
    Box(
        Modifier.fillMaxSize().safeDrawingPadding().padding(start = 16.dp, end = 16.dp, bottom = bottomInset),
        contentAlignment = Alignment.BottomCenter,
    ) {
        text?.let { Caption(it) }
    }
}

@Composable
private fun Caption(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.SemiBold,
            shadow = Shadow(Color.Black, blurRadius = 4f),
        ),
        color = Color.White,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .background(Color.Black.copy(alpha = BACKGROUND_ALPHA), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}
