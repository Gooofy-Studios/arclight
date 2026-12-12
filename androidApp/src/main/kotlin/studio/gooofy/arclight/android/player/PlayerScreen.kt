package studio.gooofy.arclight.android.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId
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
        is PlayerState.Ready -> PlayerContent(current, viewModel::onAction)
    }
}

@Composable
private fun PlayerContent(ready: PlayerState.Ready, onAction: (PlayerAction) -> Unit) {
    var areControlsVisible by remember { mutableStateOf(true) }
    Box(Modifier.fillMaxSize()) {
        Media3Player(
            plan = ready.plan,
            stream = ready.stream,
            onProgress = { position, isPlaying -> onAction(PlayerAction.Progressed(position, isPlaying)) },
            onControlsVisibilityChange = { areControlsVisible = it },
            modifier = Modifier.fillMaxSize(),
        )
        if (areControlsVisible && ready.plan.qualities.size > 1) {
            QualityMenu(
                qualities = ready.plan.qualities,
                selected = ready.stream.quality,
                onSelect = { onAction(PlayerAction.SelectQuality(it)) },
                modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding(),
            )
        }
    }
}
