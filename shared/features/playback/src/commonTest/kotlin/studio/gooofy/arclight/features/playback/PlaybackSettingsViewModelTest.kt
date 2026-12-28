package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.BufferSize
import studio.gooofy.arclight.features.playback.domain.FrameGuide
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings
import studio.gooofy.arclight.features.playback.domain.PreviewBackground
import studio.gooofy.arclight.features.playback.domain.SkipMode
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.PlayerControlRow
import studio.gooofy.arclight.features.playback.presentation.PlayerControlSection
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.features.playback.presentation.rows
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackSettingsViewModelTest {
    private val store = InMemoryPreferenceStore()
    private val client = ClientInfo("Arclight", "1", "Test", "en")
    private val preferences = DefaultPlaybackPreferences(store, client)

    @Test
    fun automaticSkipIsSaved() = runViewModelTest {
        val settings = PlaybackSettingsViewModel(preferences)

        settings.onAction(PlaybackSettingsAction.SelectIntroSkip(SkipMode.Auto))

        assertEquals(SkipMode.Auto, preferences.introSkip.value)
    }

    @Test
    fun buffersOneGigabyteUntilAnotherSizeIsChosen() = runViewModelTest {
        val settings = PlaybackSettingsViewModel(preferences)
        assertEquals("1 GB", settings.bufferSize.value.label)
        assertEquals(listOf("256 MB", "512 MB", "1 GB", "2 GB", "4 GB", "Whole video"), settings.bufferSizes.map { it.label })
        assertEquals(4L shl 30, BufferSize(4096).bytes)

        settings.onAction(PlaybackSettingsAction.SelectBufferSize(BufferSize.WholeVideo))

        assertEquals(BufferSize.WholeVideo, DefaultPlaybackPreferences(store, client).bufferSize.value)
    }

    @Test
    fun playerControlsChangedInSettingsAreSaved() = runViewModelTest {
        val settings = PlaybackSettingsViewModel(preferences)
        fun choose(title: String, label: String) {
            val row = settings.controls.value.rows(PlayerControlSection.Playback, canBoostVolume = true)
                .filterIsInstance<PlayerControlRow.Choice>().single { it.title == title }
            settings.onAction(PlaybackSettingsAction.UpdateControls(row.options.single { it.label == label }.chosen))
        }

        choose("Standby screen", "2m")
        choose("Let the screen turn off", "Never")

        val saved = DefaultPlaybackPreferences(store, client).controls.value
        assertEquals(120 to PlayerControlSettings.NEVER, saved.standbySeconds to saved.screenOffMinutes)
    }

    @Test
    fun standbyKeepsTheEarlierOnOffChoice() {
        fun standbyFrom(stored: String): Int {
            store.putString("playback_controls_pause_screen", stored)
            return DefaultPlaybackPreferences(store, client).controls.value.standbySeconds
        }

        assertEquals(PlayerControlSettings.NEVER, standbyFrom("false"))
        assertEquals(30, standbyFrom("true"))
    }

    @Test
    fun onlyTheWidescreenGuideShowsUntilOthersAreTurnedOn() = runViewModelTest {
        val settings = PlaybackSettingsViewModel(preferences)
        assertEquals(setOf(FrameGuide.Widescreen), settings.frameGuides.value)

        settings.onAction(PlaybackSettingsAction.ToggleFrameGuide(FrameGuide.Scope))
        settings.onAction(PlaybackSettingsAction.ToggleFrameGuide(FrameGuide.Widescreen))

        assertEquals(setOf(FrameGuide.Scope), DefaultPlaybackPreferences(store, client).frameGuides.value)
    }

    @Test
    fun theChosenPreviewBackgroundIsKeptForTheNextVisit() = runViewModelTest {
        val settings = PlaybackSettingsViewModel(preferences)
        assertEquals(PreviewBackground.Black, settings.previewBackground.value)

        settings.onAction(PlaybackSettingsAction.SelectPreviewBackground(PreviewBackground.White))

        assertEquals(PreviewBackground.White, DefaultPlaybackPreferences(store, client).previewBackground.value)
    }
}
