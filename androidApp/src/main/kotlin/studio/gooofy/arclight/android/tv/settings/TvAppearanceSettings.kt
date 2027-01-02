package studio.gooofy.arclight.android.tv.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.settings.domain.Appearance
import studio.gooofy.arclight.features.settings.domain.ThemeName
import studio.gooofy.arclight.features.settings.presentation.AppearanceAction
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.ui.theme.ArclightColors
import studio.gooofy.arclight.ui.theme.ArclightPalettes
import studio.gooofy.arclight.ui.theme.ArclightTheme
import studio.gooofy.arclight.ui.theme.of
import studio.gooofy.arclight.ui.themeDescriptions

private val SwatchSize = 28.dp
private val modes = listOf(Appearance.Dark, Appearance.Light)

@Composable
fun TvAppearanceSettings(viewModel: AppearanceViewModel) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    val act = viewModel::onAction
    SettingsPage("Appearance") {
        SettingsGroup("Theme", "More themes are coming.") {
            ThemeName.entries.forEach { theme ->
                SettingRow(
                    theme.name,
                    { act(AppearanceAction.SelectTheme(theme)) },
                    subtitle = themeDescriptions.getValue(theme),
                    isSelected = theme == settings.theme,
                    leading = { ThemeSwatch(ArclightPalettes.of(theme, ArclightTheme.isDark)) },
                )
            }
        }
        SettingsGroup("Mode") {
            modes.forEach { mode ->
                SettingRow(mode.name, { act(AppearanceAction.SelectAppearance(mode)) }, isSelected = mode == settings.appearance.onTv)
            }
        }
        SettingsGroup("Artwork") {
            SwitchRow("Blur backgrounds", settings.blursBackdrops, { act(AppearanceAction.BlurBackdrops(it)) }, "Softens the artwork behind movies and shows")
            SwitchRow("Blur episode backgrounds", settings.blursEpisodeBackdrops, { act(AppearanceAction.BlurEpisodeBackdrops(it)) }, "Softens the artwork behind episodes")
            SwitchRow("Use the show's artwork for episodes", settings.episodesUseShowArt, { act(AppearanceAction.UseShowArtOnEpisodes(it)) }, "When off, episodes use their own picture")
        }
    }
}

val Appearance.onTv: Appearance get() = if (this == Appearance.System) Appearance.Dark else this

@Composable
private fun ThemeSwatch(colors: ArclightColors) {
    Box(Modifier.size(SwatchSize).background(colors.bgRaised, CircleShape).border(1.dp, colors.muted, CircleShape), contentAlignment = Alignment.Center) {
        Box(Modifier.size(SwatchSize / 2).background(colors.accent, CircleShape))
    }
}

@Composable
fun TvMotionSettings(viewModel: AppearanceViewModel) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    SettingsPage("Motion and effects") {
        SettingsGroup {
            SwitchRow("Animated splash", settings.showsSplash, { viewModel.onAction(AppearanceAction.ShowSplash(it)) }, "When off, Arclight opens on the still logo")
            if (settings.showsSplash) SwitchRow("Splash sound", settings.playsSplashSound, { viewModel.onAction(AppearanceAction.PlaySplashSound(it)) }, "Plays every time Arclight opens")
        }
    }
}
