package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testStream
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.domain.SubtitleChoice
import studio.gooofy.arclight.features.playback.domain.SubtitleLanguageSetting
import studio.gooofy.arclight.features.playback.domain.SubtitleRules
import studio.gooofy.arclight.features.playback.domain.SubtitleTiming
import studio.gooofy.arclight.features.playback.domain.subtitleKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class SubtitleRulesTest {
    private val english = AudioLanguage.find("eng")
    private val version = testVersion(
        streams = listOf(
            testStream(0, StreamType.Video, "hevc"),
            testStream(1, StreamType.Audio, "aac").copy(language = "jpn"),
            testStream(2, StreamType.Audio, "aac").copy(language = "eng"),
            testStream(3, StreamType.Audio, "aac"),
            subtitle(4, "eng", "Forced", isForced = true),
            subtitle(5, "eng", "Signs & Songs"),
            subtitle(6, "eng", "English"),
            subtitle(7, "ara", "Arabic"),
        ),
    )

    @Test
    fun onlyForcedSubtitlesShowByDefault() = assertEquals(4, SubtitleRules().streamIndex(version, 1))

    @Test
    fun aRememberedTrackIsMatchedByLanguageWhenTheTitleDiffers() {
        assertEquals(7, remembered(SubtitleChoice.Track("ar", "Other release", isForced = false)).streamIndex(version, 1))
        assertEquals(5, remembered(SubtitleChoice.Track("eng", "Signs & Songs", isForced = false)).streamIndex(version, 1))
    }

    @Test
    fun rememberedOffBeatsTheLanguage() =
        assertNull(SubtitleRules(SubtitleChoice.Off, SubtitleLanguageSetting(english)).streamIndex(version, 1))

    @Test
    fun aRememberedTrackThatIsMissingFallsBackToTheLanguage() =
        assertEquals(6, SubtitleRules(SubtitleChoice.Track("fra", null, isForced = false), SubtitleLanguageSetting(english)).streamIndex(version, 1))

    @Test
    fun theLanguagePicksTheFullTrack() = assertEquals(6, SubtitleRules(setting = SubtitleLanguageSetting(english)).streamIndex(version, 2))

    @Test
    fun otherLanguagesOnlyCountsAudioKnownToBeForeign() {
        val rules = SubtitleRules(setting = SubtitleLanguageSetting(english, SubtitleTiming.OtherLanguages))

        assertEquals(6, rules.streamIndex(version, 1))
        assertEquals(4, rules.streamIndex(version, 2))
        assertEquals(4, rules.streamIndex(version, 3))
    }

    @Test
    fun episodesOfAShowShareAChoiceAndMoviesDoNot() {
        val episode = testItem().copy(type = MediaItemType.Episode, seriesName = "Dark")

        assertEquals(episode.subtitleKey, episode.copy(seriesName = "dark ").subtitleKey)
        assertNotEquals(episode.subtitleKey, testItem().copy(type = MediaItemType.Movie, seriesName = "Dark").subtitleKey)
    }

    private fun remembered(choice: SubtitleChoice) = SubtitleRules(remembered = choice)

    private fun subtitle(index: Int, language: String, title: String, isForced: Boolean = false) =
        testStream(index, StreamType.Subtitle, "subrip").copy(language = language, title = title, isForced = isForced)
}
