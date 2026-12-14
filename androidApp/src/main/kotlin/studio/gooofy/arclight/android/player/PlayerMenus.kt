package studio.gooofy.arclight.android.player

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ClosedCaptionOff
import androidx.compose.runtime.Composable
import studio.gooofy.arclight.core.player.AudioTrack
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.SubtitleTrack

@Composable
fun SubtitleMenu(
    tracks: List<SubtitleTrack>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    onOpenChange: (Boolean) -> Unit,
) {
    val off = MenuOption<Int?>(value = null, label = "Off")
    PickerMenu(
        title = "Subtitles",
        icon = if (selected == null) Icons.Outlined.ClosedCaptionOff else Icons.Filled.ClosedCaption,
        options = listOf(off) + tracks.map { MenuOption(it.streamIndex, it.label) },
        selection = selected,
        onSelect = onSelect,
        onOpenChange = onOpenChange,
    )
}

@Composable
fun AudioMenu(
    tracks: List<AudioTrack>,
    selected: Int?,
    convertsAudio: Boolean,
    onSelect: (Int) -> Unit,
    onOpenChange: (Boolean) -> Unit,
) {
    PickerMenu(
        title = "Audio",
        icon = Icons.Filled.GraphicEq,
        options = tracks.map { track ->
            val isEnabled = track.isPlayable || convertsAudio
            MenuOption<Int?>(track.streamIndex, if (isEnabled) track.label else "${track.label} (not supported)", isEnabled)
        },
        selection = selected,
        onSelect = { it?.let(onSelect) },
        onOpenChange = onOpenChange,
    )
}

@Composable
fun QualityMenu(
    options: List<QualityOption>,
    selected: QualityOption,
    onSelect: (QualityOption) -> Unit,
    onOpenChange: (Boolean) -> Unit,
) {
    PickerMenu(
        title = "Quality",
        icon = Icons.Filled.Settings,
        options = options.map { MenuOption(it, it.label) },
        selection = selected,
        onSelect = onSelect,
        onOpenChange = onOpenChange,
    )
}
