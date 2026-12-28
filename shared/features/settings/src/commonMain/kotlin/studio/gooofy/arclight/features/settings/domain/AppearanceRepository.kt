package studio.gooofy.arclight.features.settings.domain

import kotlinx.coroutines.flow.StateFlow

enum class ThemeName { Charcoal, Storm }

enum class Appearance { System, Dark, Light }

data class AppearanceSettings(
    val theme: ThemeName = ThemeName.Charcoal,
    val appearance: Appearance = Appearance.System,
    val showsMediaBadges: Boolean = true,
    val showsOnlineRatings: Boolean = true,
    val blursBackdrops: Boolean = false,
    val blursEpisodeBackdrops: Boolean = false,
    val episodesUseShowArt: Boolean = true,
    val showsSplash: Boolean = true,
    val playsSplashSound: Boolean = false,
    val showsCarousel: Boolean = true,
    val carouselResumes: Boolean = false,
    val resumeCardsPlay: Boolean = false,
    val tintsHome: Boolean = false,
    val zoomsIntoTitles: Boolean = true,
)

interface AppearanceRepository {
    val settings: StateFlow<AppearanceSettings>

    fun setTheme(theme: ThemeName)
    fun setAppearance(appearance: Appearance)
    fun setShowsMediaBadges(shows: Boolean)
    fun setShowsOnlineRatings(shows: Boolean)
    fun setBlursBackdrops(blurs: Boolean)
    fun setBlursEpisodeBackdrops(blurs: Boolean)
    fun setEpisodesUseShowArt(uses: Boolean)
    fun setShowsSplash(shows: Boolean)
    fun setPlaysSplashSound(plays: Boolean)
    fun claimSplashSound(): Boolean
    fun setShowsCarousel(shows: Boolean)
    fun setCarouselResumes(resumes: Boolean)
    fun setResumeCardsPlay(plays: Boolean)
    fun setTintsHome(tints: Boolean)
    fun setZoomsIntoTitles(zooms: Boolean)
}
