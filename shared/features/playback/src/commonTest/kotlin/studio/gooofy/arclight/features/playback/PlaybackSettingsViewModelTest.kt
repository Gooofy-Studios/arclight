package studio.gooofy.arclight.features.playback

import kotlinx.coroutines.flow.first
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.FrameGuide
import studio.gooofy.arclight.features.playback.domain.PreviewBackground
import studio.gooofy.arclight.features.playback.domain.SkipMode
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsEffect
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.PlayerControlRow
import studio.gooofy.arclight.features.playback.presentation.PlayerControlSection
import studio.gooofy.arclight.features.playback.presentation.rows
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackSettingsViewModelTest {
    private val store = InMemoryPreferenceStore()
    private val client = ClientInfo("Arclight", "1", "Test", "en")
    private val preferences = DefaultPlaybackPreferences(store, client)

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

    @Test
    fun playerControlsChangedInSettingsAreSaved() = runViewModelTest {
        val settings = PlaybackSettingsViewModel(preferences, ProAccess.Locked)
        val standby = settings.controls.value.rows(PlayerControlSection.Playback, canBoostVolume = true)
            .filterIsInstance<PlayerControlRow.Toggle>().single { it.title == "Standby screen" }
        assertEquals(true, standby.isOn)

        settings.onAction(PlaybackSettingsAction.UpdateControls(standby.toggled))

        assertEquals(false, DefaultPlaybackPreferences(store, client).controls.value.showsPauseScreen)
    }

    @Test
    fun onlyTheWidescreenGuideShowsUntilOthersAreTurnedOn() = runViewModelTest {
        val settings = PlaybackSettingsViewModel(preferences, ProAccess.Locked)
        assertEquals(setOf(FrameGuide.Widescreen), settings.frameGuides.value)

        settings.onAction(PlaybackSettingsAction.ToggleFrameGuide(FrameGuide.Scope))
        settings.onAction(PlaybackSettingsAction.ToggleFrameGuide(FrameGuide.Widescreen))

        assertEquals(setOf(FrameGuide.Scope), DefaultPlaybackPreferences(store, client).frameGuides.value)
    }

    @Test
    fun theChosenPreviewBackgroundIsKeptForTheNextVisit() = runViewModelTest {
        val settings = PlaybackSettingsViewModel(preferences, ProAccess.Locked)
        assertEquals(PreviewBackground.Black, settings.previewBackground.value)

        settings.onAction(PlaybackSettingsAction.SelectPreviewBackground(PreviewBackground.White))

        assertEquals(PreviewBackground.White, DefaultPlaybackPreferences(store, client).previewBackground.value)
    }
}
