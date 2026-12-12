package studio.gooofy.arclight.android.player

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.player.PlaybackMethod
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.PlayerViewModel

@Composable
fun PlayerScreen(sourceId: SourceId, itemId: ItemId) {
    val capabilities = rememberDeviceCapabilities()
    val viewModel: PlayerViewModel = koinViewModel { parametersOf(sourceId, itemId, capabilities) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        PlayerState.Preparing -> CircularProgressIndicator()
        is PlayerState.Failed -> Text(current.error.userMessage)
        is PlayerState.Ready -> when (current.plan.method) {
            PlaybackMethod.DirectPlay -> Media3Player(
                plan = current.plan,
                onProgress = { position, isPlaying -> viewModel.onAction(PlayerAction.Progressed(position, isPlaying)) },
                modifier = Modifier.fillMaxSize(),
            )
            PlaybackMethod.Unsupported -> Text("Can't play this file yet: ${current.plan.reasons.joinToString()}")
        }
    }
}
