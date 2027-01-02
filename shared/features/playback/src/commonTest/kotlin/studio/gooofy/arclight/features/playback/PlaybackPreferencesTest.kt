package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.features.playback.domain.TvOutputSettings
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.features.playback.domain.DolbyVisionChoice
import studio.gooofy.arclight.features.playback.domain.prefersHdr10
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.domain.SkipMode
import studio.gooofy.arclight.features.playback.domain.SubtitleBackground
import studio.gooofy.arclight.features.playback.domain.SubtitleColor
import studio.gooofy.arclight.features.playback.domain.SubtitleOpacity
import studio.gooofy.arclight.features.playback.domain.SubtitlePosition
import studio.gooofy.arclight.features.playback.domain.SubtitleSize
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
import studio.gooofy.arclight.features.playback.domain.SubtitleChoice
import studio.gooofy.arclight.features.playback.domain.SubtitleLanguageSetting
import studio.gooofy.arclight.features.playback.domain.SubtitleTiming
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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
    fun skipsTenSecondsUntilAnotherLengthIsChosen() {
        assertEquals(10, preferences().controls.value.skipSeconds)

        preferences().setControls(preferences().controls.value.copy(skipSeconds = 5))

        assertEquals(5, preferences().controls.value.skipSeconds)
    }

    @Test
    fun showsTheDownloadSpeedUntilItIsTurnedOff() {
        assertTrue(preferences().controls.value.showsDownloadSpeed)

        preferences().setControls(preferences().controls.value.copy(showsDownloadSpeed = false))

        assertFalse(preferences().controls.value.showsDownloadSpeed)
    }

    @Test
    fun volumeBoostStaysOnOnceTurnedOn() {
        assertFalse(preferences().controls.value.boostsVolume)

        preferences().setControls(preferences().controls.value.copy(boostsVolume = true))

        assertTrue(preferences().controls.value.boostsVolume)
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

    @Test
    fun keepsTheSubtitleStyle() {
        val style = SubtitleStyle(SubtitleSize.Large, SubtitleColor.Yellow, SubtitleBackground.Box, SubtitleOpacity(80), SubtitlePosition(15))

        preferences().setSubtitleStyle(style)

        assertEquals(style, preferences().subtitleStyle.value)
    }

    @Test
    fun keepsTheSubtitleLanguageAndWhatWasPicked() {
        val setting = SubtitleLanguageSetting(AudioLanguage.find("eng"), SubtitleTiming.OtherLanguages)
        val track = SubtitleChoice.Track("ara", "Full\tdialogue", isForced = false)
        preferences().run {
            setSubtitleLanguage(setting)
            setRememberedSubtitle("show", track)
            setRememberedSubtitle("movie", SubtitleChoice.Off)
        }

        val restored = preferences()

        assertEquals(setting, restored.subtitleLanguage.value)
        assertEquals(track.copy(title = "Full dialogue"), restored.rememberedSubtitle("show"))
        assertEquals(SubtitleChoice.Off, restored.rememberedSubtitle("movie"))
        assertEquals(null, restored.rememberedSubtitle("other"))
    }

    @Test
    fun aTitleChoiceOverridesTheHdr10Preference() {
        val source = SourceId("source")
        preferences().apply {
            setPrefersHdr10(true)
            setDolbyVisionChoice(source, ItemId("keep"), DolbyVisionChoice.DolbyVision)
        }

        val preferences = preferences()
        assertEquals(true, preferences.prefersHdr10(source, ItemId("other")))
        assertEquals(false, preferences.prefersHdr10(source, ItemId("keep")))
    }

    @Test
    fun tvOutputStartsOnAndIsRemembered() {
        assertEquals(TvOutputSettings(matchesFrameRate = true, sendsOriginalSound = true), preferences().tvOutput.value)

        preferences().setTvOutput(TvOutputSettings(matchesFrameRate = false))

        assertEquals(TvOutputSettings(matchesFrameRate = false, sendsOriginalSound = true), preferences().tvOutput.value)
    }

    private fun preferences() = DefaultPlaybackPreferences(store, ClientInfo("Arclight", "1", "Test", "ar"))
}
