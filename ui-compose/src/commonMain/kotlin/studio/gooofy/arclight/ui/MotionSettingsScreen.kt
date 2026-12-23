package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.settings.presentation.AppearanceAction
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.components.ToggleRow

@Composable
fun MotionSettingsScreen(viewModel: AppearanceViewModel, onBack: () -> Unit, contentPadding: PaddingValues) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    SettingsPage("Motion and effects", onBack, contentPadding) {
        SettingsGroup {
            ToggleRow(
                "Zoom into titles",
                settings.zoomsIntoTitles,
                { viewModel.onAction(AppearanceAction.ZoomIntoTitles(it)) },
                subtitle = "A movie or show grows out of the poster you tap",
            )
            ListDivider()
            ToggleRow(
                "Blur backgrounds",
                settings.blursBackdrops,
                { viewModel.onAction(AppearanceAction.BlurBackdrops(it)) },
                subtitle = "Softens the artwork behind movies and shows",
            )
        }
        SettingsGroup {
            ToggleRow(
                "Animated splash",
                settings.showsSplash,
                { viewModel.onAction(AppearanceAction.ShowSplash(it)) },
                subtitle = "When off, Arclight opens on the still logo",
            )
            if (settings.showsSplash) {
                ListDivider()
                ToggleRow(
                    "Splash sound",
                    settings.playsSplashSound,
                    { viewModel.onAction(AppearanceAction.PlaySplashSound(it)) },
                    subtitle = "Plays every time Arclight opens, unless your device is on silent",
                )
            }
        }
    }
}
