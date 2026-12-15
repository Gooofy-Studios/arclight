package studio.gooofy.arclight.android.player

import androidx.compose.runtime.Composable
import studio.gooofy.arclight.core.player.AudioTrack
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.SubtitleTrack
import studio.gooofy.arclight.core.player.VersionOption
import studio.gooofy.arclight.ui.components.MenuOption
import studio.gooofy.arclight.ui.theme.ArclightIcons

@Composable
fun SubtitleMenu(
    tracks: List<SubtitleTrack>,
    selected: Int?,
    sync: SyncControl,
    onSelect: (Int?) -> Unit,
    onOpenChange: (Boolean) -> Unit,
) {
    val off = MenuOption<Int?>(value = null, label = "Off")
    PickerMenu(
        title = "Subtitles",
        icon = ArclightIcons.Cc,
        options = listOf(off) + tracks.map { MenuOption(it.streamIndex, it.label) },
        selection = selected,
        onSelect = onSelect,
        onOpenChange = onOpenChange,
        isActive = selected != null,
        sync = sync,
    )
}

@Composable
fun AudioMenu(
    tracks: List<AudioTrack>,
    selected: Int?,
    convertsAudio: Boolean,
    sync: SyncControl,
    onSelect: (Int) -> Unit,
    onOpenChange: (Boolean) -> Unit,
) {
    PickerMenu(
        title = "Audio",
        icon = ArclightIcons.Audio,
        options = tracks.map { track ->
            val isEnabled = track.isPlayable || convertsAudio
            MenuOption<Int?>(track.streamIndex, if (isEnabled) track.label else "${track.label} (not supported)", isEnabled)
        },
        selection = selected,
        onSelect = { it?.let(onSelect) },
        onOpenChange = onOpenChange,
        sync = sync,
    )
}

@Composable
fun VersionMenu(
    options: List<VersionOption>,
    selected: VersionOption,
    onSelect: (VersionOption) -> Unit,
    onOpenChange: (Boolean) -> Unit,
) {
    PickerMenu(
        title = "Version",
        icon = ArclightIcons.Film,
        options = options.map { MenuOption(it, it.label) },
        selection = selected,
        onSelect = onSelect,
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
        icon = ArclightIcons.Hq,
        options = options.map { MenuOption(it, it.label) },
        selection = selected,
        onSelect = onSelect,
        onOpenChange = onOpenChange,
    )
}
