package studio.gooofy.arclight.android.player

import studio.gooofy.arclight.ui.components.PanelOptionRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import studio.gooofy.arclight.features.cast.domain.NearbyDevice
import studio.gooofy.arclight.features.cast.presentation.CastDevicesViewModel
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun CastPanel(ready: PlayerState.Ready, isSheet: Boolean, onAction: (PlayerAction) -> Unit, close: () -> Unit) {
    val viewModel: CastDevicesViewModel = koinViewModel()
    val nearby by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    fun isPlaying(on: NearbyDevice) = ready.device != null && ready.castingTo == on.name

    PlayerPanel("Cast", isSheet, close) {
        PanelSectionHeader("Arclight on this Wi-Fi")
        if (nearby.devices.isEmpty()) EmptyNote()
        nearby.devices.forEach { device ->
            PanelOptionRow(device.name, isPlaying(device), onClick = {
                if (!isPlaying(device)) onAction(PlayerAction.CastToDevice(device))
                close()
            })
        }
        if (ready.device == null) {
            PanelSectionHeader("Other devices")
            PanelNavigationRow("Google Cast", ready.castingTo) { showCastDevices(context) }
        } else {
            PanelOptionRow("Stop casting", isSelected = false, onClick = {
                onAction(PlayerAction.CastToDevice(null))
                close()
            })
        }
    }
}

@Composable
private fun EmptyNote() {
    Text(
        "Open Arclight on another phone or tablet on this Wi-Fi to cast with subtitles.",
        style = ArclightTheme.typography.secondary,
        color = ArclightTheme.colors.muted,
        modifier = Modifier.padding(horizontal = 22.dp, vertical = ArclightSpace.xs),
    )
}
