package studio.gooofy.arclight.features.settings.domain

import kotlinx.coroutines.flow.StateFlow

enum class ThemeName { Charcoal, Storm }

enum class Appearance { System, Dark, Light }

data class AppearanceSettings(
    val theme: ThemeName = ThemeName.Charcoal,
    val appearance: Appearance = Appearance.System,
    val showsMediaBadges: Boolean = true,
    val blursBackdrops: Boolean = true,
    val showsSplash: Boolean = true,
    val playsSplashSound: Boolean = true,
    val showsCarousel: Boolean = true,
    val tintsHome: Boolean = false,
    val glitchesTabSwitch: Boolean = false,
    val glitchesRows: Boolean = true,
    val glitchesTitles: Boolean = true,
    val zoomsIntoTitles: Boolean = true,
)

interface AppearanceRepository {
    val settings: StateFlow<AppearanceSettings>

    fun setTheme(theme: ThemeName)
    fun setAppearance(appearance: Appearance)
    fun setShowsMediaBadges(shows: Boolean)
    fun setBlursBackdrops(blurs: Boolean)
    fun setShowsSplash(shows: Boolean)
    fun setPlaysSplashSound(plays: Boolean)
    fun setShowsCarousel(shows: Boolean)
    fun setTintsHome(tints: Boolean)
    fun setGlitchesTabSwitch(glitches: Boolean)
    fun setGlitchesRows(glitches: Boolean)
    fun setGlitchesTitles(glitches: Boolean)
    fun setZoomsIntoTitles(zooms: Boolean)
}
