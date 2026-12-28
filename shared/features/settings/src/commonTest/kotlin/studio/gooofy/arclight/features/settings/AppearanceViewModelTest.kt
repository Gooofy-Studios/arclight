package studio.gooofy.arclight.features.settings

import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.features.settings.data.DefaultAppearanceRepository
import studio.gooofy.arclight.features.settings.domain.Appearance
import studio.gooofy.arclight.features.settings.domain.AppearanceSettings
import studio.gooofy.arclight.features.settings.domain.ThemeName
import studio.gooofy.arclight.features.settings.presentation.AppearanceAction
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppearanceViewModelTest {
    private val store = InMemoryPreferenceStore()

    @Test
    fun defaultsToCharcoalFollowingTheSystem() = runViewModelTest {
        val viewModel = AppearanceViewModel(DefaultAppearanceRepository(store))

        assertEquals(AppearanceSettings(ThemeName.Charcoal, Appearance.System), viewModel.state.value)
        viewModel.clear()
    }

    @Test
    fun selectionsAreKeptForTheNextLaunch() = runViewModelTest {
        val viewModel = AppearanceViewModel(DefaultAppearanceRepository(store))

        viewModel.onAction(AppearanceAction.SelectTheme(ThemeName.Storm))
        viewModel.onAction(AppearanceAction.SelectAppearance(Appearance.Light))
        viewModel.onAction(AppearanceAction.ShowMediaBadges(false))
        viewModel.onAction(AppearanceAction.ShowOnlineRatings(false))
        viewModel.onAction(AppearanceAction.BlurBackdrops(true))
        viewModel.onAction(AppearanceAction.BlurEpisodeBackdrops(true))
        viewModel.onAction(AppearanceAction.UseShowArtOnEpisodes(false))
        viewModel.onAction(AppearanceAction.ShowCarousel(false))
        viewModel.onAction(AppearanceAction.ResumeInCarousel(true))
        viewModel.onAction(AppearanceAction.PlayFromResumeCards(true))
        viewModel.onAction(AppearanceAction.TintHome(true))
        viewModel.onAction(AppearanceAction.ZoomIntoTitles(false))
        viewModel.clear()

        val expected = AppearanceSettings(
            ThemeName.Storm,
            Appearance.Light,
            showsMediaBadges = false,
            showsOnlineRatings = false,
            blursBackdrops = true,
            blursEpisodeBackdrops = true,
            episodesUseShowArt = false,
            showsCarousel = false,
            carouselResumes = true,
            resumeCardsPlay = true,
            tintsHome = true,
            zoomsIntoTitles = false,
        )
        assertEquals(expected, DefaultAppearanceRepository(store).settings.value)
    }

    @Test
    fun unknownStoredValuesFallBackToDefaults() = runViewModelTest {
        store.putString("appearance_theme", "Ink")

        assertEquals(AppearanceSettings(), DefaultAppearanceRepository(store).settings.value)
    }

    @Test
    fun theSplashSoundPlaysOnlyOnTheFirstOpen() {
        assertTrue(DefaultAppearanceRepository(store).claimSplashSound())
        assertFalse(DefaultAppearanceRepository(store).claimSplashSound())
        assertFalse(DefaultAppearanceRepository(store).settings.value.playsSplashSound)
    }

    @Test
    fun turningTheSplashSoundOnPlaysItOnEveryOpen() {
        DefaultAppearanceRepository(store).claimSplashSound()
        DefaultAppearanceRepository(store).setPlaysSplashSound(true)

        repeat(2) { assertTrue(DefaultAppearanceRepository(store).claimSplashSound()) }
    }

    @Test
    fun aSplashSoundTurnedOffEarlierStaysSilent() {
        DefaultAppearanceRepository(store).setPlaysSplashSound(false)

        assertFalse(DefaultAppearanceRepository(store).claimSplashSound())
    }
}
