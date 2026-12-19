package studio.gooofy.arclight.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import studio.gooofy.arclight.features.settings.domain.Appearance
import studio.gooofy.arclight.features.settings.domain.AppearanceSettings
import studio.gooofy.arclight.features.settings.domain.ThemeName

private val LocalArclightColors = staticCompositionLocalOf { ArclightPalettes.CharcoalDark }
private val LocalArclightTypography = staticCompositionLocalOf<ArclightTypography> { error("ArclightTheme is not set") }
private val LocalIsDark = staticCompositionLocalOf { true }
private val LocalSettings = staticCompositionLocalOf { AppearanceSettings() }

object ArclightTheme {
    val colors: ArclightColors
        @Composable @ReadOnlyComposable get() = LocalArclightColors.current

    val typography: ArclightTypography
        @Composable @ReadOnlyComposable get() = LocalArclightTypography.current

    val isDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalIsDark.current

    val name: ThemeName
        @Composable @ReadOnlyComposable get() = LocalSettings.current.theme

    val inverted: ArclightColors
        @Composable @ReadOnlyComposable get() = ArclightPalettes.of(LocalSettings.current.theme, !LocalIsDark.current)
}

@Composable
fun ArclightTheme(settings: AppearanceSettings, typography: ArclightTypography, content: @Composable () -> Unit) {
    val isDark = settings.appearance.isDark(isSystemInDarkTheme())
    val colors = ArclightPalettes.of(settings.theme, isDark)
    CompositionLocalProvider(
        LocalArclightColors provides colors,
        LocalArclightTypography provides typography,
        LocalIsDark provides isDark,
        LocalSettings provides settings,
    ) {
        MaterialTheme(colorScheme = materialColors(colors, isDark), typography = materialTypography(typography)) {
            CompositionLocalProvider(LocalContentColor provides colors.text, content = content)
        }
    }
}

@Composable
fun ArclightDarkTheme(content: @Composable () -> Unit) {
    ArclightTheme(LocalSettings.current.copy(appearance = Appearance.Dark), ArclightTheme.typography, content)
}

private fun Appearance.isDark(systemIsDark: Boolean): Boolean = when (this) {
    Appearance.System -> systemIsDark
    Appearance.Dark -> true
    Appearance.Light -> false
}

fun ArclightPalettes.of(theme: ThemeName, isDark: Boolean): ArclightColors = when (theme) {
    ThemeName.Charcoal -> if (isDark) CharcoalDark else CharcoalLight
    ThemeName.Storm -> if (isDark) StormDark else StormLight
}

private fun materialColors(colors: ArclightColors, isDark: Boolean): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        secondary = colors.accent,
        onSecondary = colors.onAccent,
        background = colors.bg,
        onBackground = colors.text,
        surface = colors.surface,
        onSurface = colors.text,
        surfaceVariant = colors.raised,
        onSurfaceVariant = colors.muted,
        surfaceContainer = colors.surface,
        surfaceContainerHigh = colors.raised,
        outline = colors.line,
        outlineVariant = colors.line,
    )
}

private fun materialTypography(typography: ArclightTypography) = Typography(
    bodyLarge = typography.body,
    bodyMedium = typography.body,
    bodySmall = typography.secondary,
    labelLarge = typography.button,
    labelMedium = typography.caption,
    titleMedium = typography.bodyStrong,
)
