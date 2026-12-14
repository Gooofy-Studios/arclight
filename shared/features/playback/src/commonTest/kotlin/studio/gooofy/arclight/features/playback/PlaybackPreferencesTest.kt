package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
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

    private fun preferences() = DefaultPlaybackPreferences(store, ClientInfo("Arclight", "1", "Test", "ar"))
}
