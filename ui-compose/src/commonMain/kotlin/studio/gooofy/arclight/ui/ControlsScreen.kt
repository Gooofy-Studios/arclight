package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.PlayerGuide
import studio.gooofy.arclight.features.settings.presentation.AboutCopy
import studio.gooofy.arclight.features.settings.presentation.AppShortcut
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage

@Composable
fun ControlsScreen(viewModel: PlaybackSettingsViewModel, shortcutModifier: String, onBack: () -> Unit, contentPadding: PaddingValues) {
    val controls by viewModel.controls.collectAsStateWithLifecycle()
    SettingsPage(AboutCopy.CONTROLS, onBack, contentPadding) {
        HintGroup(AboutCopy.CONTROLS_GESTURES, PlayerGuide.gestures(controls), footer = AboutCopy.CONTROLS_GESTURES_NOTE) {
            ListRow(it.title, subtitle = it.control, showsChevron = false)
        }
        HintGroup(AboutCopy.CONTROLS_PLAYER_KEYS, PlayerGuide.keys) { ListRow(it.title, value = it.control, showsChevron = false) }
        HintGroup(AboutCopy.CONTROLS_APP_KEYS, AppShortcut.entries) { ListRow(it.title, value = it.label(shortcutModifier), showsChevron = false) }
    }
}

@Composable
private fun <T> HintGroup(header: String, hints: List<T>, footer: String? = null, row: @Composable (T) -> Unit) {
    SettingsGroup(header = header, footer = footer) {
        hints.forEachIndexed { index, hint ->
            if (index > 0) ListDivider()
            row(hint)
        }
    }
}
