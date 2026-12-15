package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.domain.SkipMode
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackPreferencesTest {
    private val store = InMemoryPreferenceStore()

    @Test
    fun usesTheDeviceLanguageUntilOneIsChosen() {
        assertEquals("Arabic", preferences().audioLanguage.value.effective?.name)
    }

    @Test
    fun keepsTheChosenLanguage() {
        preferences().setAudioLanguage(AudioLanguage.find("ja"))

        assertEquals("Japanese", preferences().audioLanguage.value.effective?.name)
    }

    @Test
    fun choosingDeviceLanguageClearsTheChoice() {
        preferences().setAudioLanguage(AudioLanguage.find("ja"))
        preferences().setAudioLanguage(null)

        assertEquals("Arabic", preferences().audioLanguage.value.effective?.name)
    }

    @Test
    fun asksBeforeSkippingAndPlaysNextEpisodesByDefault() {
        val preferences = preferences()

        assertEquals(SkipMode.Ask, preferences.introSkip.value)
        assertEquals(SkipMode.Ask, preferences.creditsSkip.value)
        assertEquals(true, preferences.playsNextEpisode.value)
    }

    @Test
    fun keepsTheSkipAndNextEpisodeChoices() {
        preferences().apply {
            setIntroSkip(SkipMode.Auto)
            setCreditsSkip(SkipMode.Off)
            setPlaysNextEpisode(false)
        }

        val preferences = preferences()
        assertEquals(SkipMode.Auto, preferences.introSkip.value)
        assertEquals(SkipMode.Off, preferences.creditsSkip.value)
        assertEquals(false, preferences.playsNextEpisode.value)
    }

    private fun preferences() = DefaultPlaybackPreferences(store, ClientInfo("Arclight", "1", "Test", "ar"))
}
