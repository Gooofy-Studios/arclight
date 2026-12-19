package studio.gooofy.arclight.features.settings.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.features.settings.domain.Appearance
import studio.gooofy.arclight.features.settings.domain.AppearanceRepository
import studio.gooofy.arclight.features.settings.domain.AppearanceSettings
import studio.gooofy.arclight.features.settings.domain.ThemeName

class DefaultAppearanceRepository(private val store: PreferenceStore) : AppearanceRepository {
    private val _settings = MutableStateFlow(load())

    override val settings: StateFlow<AppearanceSettings> = _settings.asStateFlow()

    override fun setTheme(theme: ThemeName) {
        store.putString(THEME_KEY, theme.name)
        _settings.update { it.copy(theme = theme) }
    }

    override fun setAppearance(appearance: Appearance) {
        store.putString(APPEARANCE_KEY, appearance.name)
        _settings.update { it.copy(appearance = appearance) }
    }

    override fun setShowsMediaBadges(shows: Boolean) {
        store.putString(MEDIA_BADGES_KEY, shows.toString())
        _settings.update { it.copy(showsMediaBadges = shows) }
    }

    override fun setBlursBackdrops(blurs: Boolean) {
        store.putString(BLUR_BACKDROPS_KEY, blurs.toString())
        _settings.update { it.copy(blursBackdrops = blurs) }
    }

    override fun setShowsSplash(shows: Boolean) {
        store.putString(SPLASH_KEY, shows.toString())
        _settings.update { it.copy(showsSplash = shows) }
    }

    override fun setPlaysSplashSound(plays: Boolean) {
        store.putString(SPLASH_SOUND_KEY, plays.toString())
        _settings.update { it.copy(playsSplashSound = plays) }
    }

    fun reload() {
        _settings.value = load()
    }

    private fun load(): AppearanceSettings {
        val defaults = AppearanceSettings()
        return AppearanceSettings(
            theme = store.enumValue(THEME_KEY) ?: defaults.theme,
            appearance = store.enumValue(APPEARANCE_KEY) ?: defaults.appearance,
            showsMediaBadges = store.getString(MEDIA_BADGES_KEY)?.toBooleanStrictOrNull() ?: defaults.showsMediaBadges,
            blursBackdrops = store.getString(BLUR_BACKDROPS_KEY)?.toBooleanStrictOrNull() ?: defaults.blursBackdrops,
            showsSplash = store.getString(SPLASH_KEY)?.toBooleanStrictOrNull() ?: defaults.showsSplash,
            playsSplashSound = store.getString(SPLASH_SOUND_KEY)?.toBooleanStrictOrNull() ?: defaults.playsSplashSound,
        )
    }

    private inline fun <reified T : Enum<T>> PreferenceStore.enumValue(key: String): T? =
        getString(key)?.let { stored -> enumValues<T>().firstOrNull { it.name == stored } }

    companion object {
        private const val THEME_KEY = "appearance_theme"
        private const val APPEARANCE_KEY = "appearance_mode"
        private const val MEDIA_BADGES_KEY = "appearance_media_badges"
        private const val BLUR_BACKDROPS_KEY = "appearance_blur_backdrops"
        private const val SPLASH_KEY = "appearance_splash"
        private const val SPLASH_SOUND_KEY = "appearance_splash_sound"

        val SYNCED_KEYS = setOf(THEME_KEY, MEDIA_BADGES_KEY, BLUR_BACKDROPS_KEY, SPLASH_KEY, SPLASH_SOUND_KEY)
    }
}
