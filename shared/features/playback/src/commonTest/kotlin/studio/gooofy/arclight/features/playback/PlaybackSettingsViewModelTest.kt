package studio.gooofy.arclight.features.playback

import kotlinx.coroutines.flow.first
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.SkipMode
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsEffect
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackSettingsViewModelTest {
    private val preferences = DefaultPlaybackPreferences(InMemoryPreferenceStore(), ClientInfo("Arclight", "1", "Test", "en"))

    @Test
    fun automaticSkipWithoutProOpensThePaywall() = runViewModelTest {
        val settings = PlaybackSettingsViewModel(preferences, ProAccess.Locked)

        settings.onAction(PlaybackSettingsAction.SelectIntroSkip(SkipMode.Auto))

        assertEquals(PlaybackSettingsEffect.ShowPaywall, settings.effects.first())
        assertEquals(SkipMode.Ask, preferences.introSkip.value)
    }

    @Test
    fun aSavedAutomaticSkipShowsAsAskWithoutPro() = runViewModelTest {
        preferences.setCreditsSkip(SkipMode.Auto)

        val settings = PlaybackSettingsViewModel(preferences, ProAccess.Locked)

        assertEquals(SkipMode.Ask, settings.episodes.value.creditsSkip)
    }

    @Test
    fun proSavesAutomaticSkip() = runViewModelTest {
        val settings = PlaybackSettingsViewModel(preferences, ProAccess.Unlocked)

        settings.onAction(PlaybackSettingsAction.SelectIntroSkip(SkipMode.Auto))

        assertEquals(SkipMode.Auto, preferences.introSkip.value)
    }

    @Test
    fun downloadsTheWholeVideoUntilTurnedOff() = runViewModelTest {
        val settings = PlaybackSettingsViewModel(preferences, ProAccess.Locked)
        assertEquals(true, settings.downloadsWholeVideo.value)

        settings.onAction(PlaybackSettingsAction.SetDownloadsWholeVideo(false))

        assertEquals(false, preferences.downloadsWholeVideo.value)
    }
}
