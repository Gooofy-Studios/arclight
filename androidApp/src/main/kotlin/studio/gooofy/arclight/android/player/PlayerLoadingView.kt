package studio.gooofy.arclight.android.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import studio.gooofy.arclight.features.playback.presentation.LoadingMessage
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme
import kotlin.time.Duration.Companion.seconds

private val TICK = 1.seconds
private val MessageShadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset.Zero, blurRadius = 8f)

@Composable
fun PlayerLoadingView(isConverted: Boolean, hasStarted: Boolean, modifier: Modifier = Modifier) {
    var elapsed by remember { mutableDoubleStateOf(0.0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(TICK)
            elapsed += 1
        }
    }
    Column(
        modifier.padding(horizontal = ArclightSpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.s),
    ) {
        CircularProgressIndicator(color = ArclightTheme.colors.accent)
        AnimatedContent(LoadingMessage.text(elapsed, isConverted, hasStarted), transitionSpec = { fadeIn() togetherWith fadeOut() }) { message ->
            message?.let {
                Text(it, style = ArclightTheme.typography.secondary.copy(shadow = MessageShadow), color = Color.White, textAlign = TextAlign.Center)
            }
        }
    }
}
