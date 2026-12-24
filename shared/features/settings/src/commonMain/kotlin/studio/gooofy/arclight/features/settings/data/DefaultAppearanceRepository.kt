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

    override fun setShowsMediaBadges(shows: Boolean) = setFlag(MEDIA_BADGES_KEY, shows) { copy(showsMediaBadges = shows) }

    override fun setShowsOnlineRatings(shows: Boolean) = setFlag(ONLINE_RATINGS_KEY, shows) { copy(showsOnlineRatings = shows) }

    override fun setBlursBackdrops(blurs: Boolean) = setFlag(BLUR_BACKDROPS_KEY, blurs) { copy(blursBackdrops = blurs) }

    override fun setShowsSplash(shows: Boolean) = setFlag(SPLASH_KEY, shows) { copy(showsSplash = shows) }

    override fun setPlaysSplashSound(plays: Boolean) = setFlag(SPLASH_SOUND_KEY, plays) { copy(playsSplashSound = plays) }

    override fun claimSplashSound(): Boolean {
        val isFirstSplash = store.flag(SPLASH_SOUND_PLAYED_KEY) != true
        if (isFirstSplash) store.putString(SPLASH_SOUND_PLAYED_KEY, true.toString())
        return store.flag(SPLASH_SOUND_KEY) ?: isFirstSplash
    }

    override fun setShowsCarousel(shows: Boolean) = setFlag(CAROUSEL_KEY, shows) { copy(showsCarousel = shows) }

    override fun setCarouselResumes(resumes: Boolean) = setFlag(CAROUSEL_RESUMES_KEY, resumes) { copy(carouselResumes = resumes) }

    override fun setTintsHome(tints: Boolean) = setFlag(HOME_TINT_KEY, tints) { copy(tintsHome = tints) }

    override fun setZoomsIntoTitles(zooms: Boolean) = setFlag(TITLE_ZOOM_KEY, zooms) { copy(zoomsIntoTitles = zooms) }

    fun reload() {
        _settings.value = load()
    }

    private fun setFlag(key: String, value: Boolean, change: AppearanceSettings.() -> AppearanceSettings) {
        store.putString(key, value.toString())
        _settings.update(change)
    }

    private fun load(): AppearanceSettings {
        val defaults = AppearanceSettings()
        return AppearanceSettings(
            theme = store.enumValue(THEME_KEY) ?: defaults.theme,
            appearance = store.enumValue(APPEARANCE_KEY) ?: defaults.appearance,
            showsMediaBadges = store.flag(MEDIA_BADGES_KEY) ?: defaults.showsMediaBadges,
            showsOnlineRatings = store.flag(ONLINE_RATINGS_KEY) ?: defaults.showsOnlineRatings,
            blursBackdrops = store.flag(BLUR_BACKDROPS_KEY) ?: defaults.blursBackdrops,
            showsSplash = store.flag(SPLASH_KEY) ?: defaults.showsSplash,
            playsSplashSound = store.flag(SPLASH_SOUND_KEY) ?: defaults.playsSplashSound,
            showsCarousel = store.flag(CAROUSEL_KEY) ?: defaults.showsCarousel,
            carouselResumes = store.flag(CAROUSEL_RESUMES_KEY) ?: defaults.carouselResumes,
            tintsHome = store.flag(HOME_TINT_KEY) ?: defaults.tintsHome,
            zoomsIntoTitles = store.flag(TITLE_ZOOM_KEY) ?: defaults.zoomsIntoTitles,
        )
    }

    private fun PreferenceStore.flag(key: String): Boolean? = getString(key)?.toBooleanStrictOrNull()

    private inline fun <reified T : Enum<T>> PreferenceStore.enumValue(key: String): T? =
        getString(key)?.let { stored -> enumValues<T>().firstOrNull { it.name == stored } }

    companion object {
        private const val THEME_KEY = "appearance_theme"
        private const val APPEARANCE_KEY = "appearance_mode"
        private const val MEDIA_BADGES_KEY = "appearance_media_badges"
        private const val ONLINE_RATINGS_KEY = "appearance_online_ratings"
        private const val BLUR_BACKDROPS_KEY = "appearance_blur_backdrops"
        private const val SPLASH_KEY = "appearance_splash"
        private const val SPLASH_SOUND_KEY = "appearance_splash_sound"
        private const val SPLASH_SOUND_PLAYED_KEY = "appearance_splash_sound_played"
        private const val CAROUSEL_KEY = "appearance_home_carousel"
        private const val CAROUSEL_RESUMES_KEY = "appearance_home_carousel_resumes"
        private const val HOME_TINT_KEY = "appearance_home_tint"
        private const val TITLE_ZOOM_KEY = "appearance_title_zoom"

        val SYNCED_KEYS = setOf(
            THEME_KEY,
            MEDIA_BADGES_KEY,
            ONLINE_RATINGS_KEY,
            BLUR_BACKDROPS_KEY,
            SPLASH_KEY,
            SPLASH_SOUND_KEY,
            TITLE_ZOOM_KEY,
        )

        val SYNCED_HOME_KEYS = setOf(CAROUSEL_KEY, CAROUSEL_RESUMES_KEY, HOME_TINT_KEY)
    }
}
