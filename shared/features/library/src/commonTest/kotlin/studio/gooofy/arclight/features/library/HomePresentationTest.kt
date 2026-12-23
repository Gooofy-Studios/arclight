package studio.gooofy.arclight.features.library

import studio.gooofy.arclight.core.model.DvProfile
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.model.Suggestion
import studio.gooofy.arclight.core.model.SuggestionReason
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testStream
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.features.library.presentation.HomeGreeting
import studio.gooofy.arclight.features.library.presentation.HomePick
import studio.gooofy.arclight.features.library.presentation.durationLabel
import studio.gooofy.arclight.features.library.presentation.filamentFraction
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.playerSubtitle
import studio.gooofy.arclight.features.library.presentation.progressFraction
import studio.gooofy.arclight.features.library.presentation.resumeLabel
import studio.gooofy.arclight.features.library.presentation.resumeLines
import studio.gooofy.arclight.features.library.presentation.searchLabel
import studio.gooofy.arclight.features.library.presentation.tag
import studio.gooofy.arclight.features.library.presentation.qualityBadge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HomePresentationTest {
    @Test
    fun greetingFollowsTheTimeOfDay() {
        assertEquals("Good morning", HomeGreeting.forHour(8))
        assertEquals("Good afternoon", HomeGreeting.forHour(14))
        assertEquals("Good evening", HomeGreeting.forHour(21))
        assertEquals("Good evening", HomeGreeting.forHour(2))
    }

    @Test
    fun badgeNamesUhdAndDolbyVision() {
        val video = testStream(0, StreamType.Video, "hevc", dvProfile = DvProfile(8, 6, 1), width = 3840, height = 2160)

        assertEquals("4K DV", testItem(versions = listOf(testVersion(streams = listOf(video)))).qualityBadge)
    }

    @Test
    fun hdVideoHasNoBadge() {
        val video = testStream(0, StreamType.Video, "h264", width = 1920, height = 1080)

        assertNull(testItem(versions = listOf(testVersion(streams = listOf(video)))).qualityBadge)
        assertNull(testItem(versions = emptyList()).qualityBadge)
    }

    @Test
    fun resumeLabelNamesEpisodeAndTimeLeft() {
        val episode = testItem(type = MediaItemType.Episode, title = "Woe's Hollow", positionSeconds = 1_200.0)
            .copy(seriesName = "Severance", seasonNumber = 2, episodeNumber = 4, runtimeSeconds = 2_580.0)

        assertEquals("Severance", episode.headline)
        assertEquals("S2 E4, Woe's Hollow. 23 min left", episode.resumeLabel)
        assertEquals(1_200f / 2_580f, episode.progressFraction)
        assertEquals(listOf("S2 E4, Woe's Hollow"), episode.copy(userData = episode.userData.copy(positionSeconds = 0.0)).resumeLines)
    }

    @Test
    fun filamentIsFullOnceWatchedAndHiddenWhenNotStarted() {
        val item = testItem(type = MediaItemType.Movie, title = "Dune").copy(runtimeSeconds = 1_000.0)

        assertNull(item.filamentFraction)
        assertEquals(0.25f, item.copy(userData = item.userData.copy(positionSeconds = 250.0)).filamentFraction)
        assertEquals(1f, item.copy(userData = item.userData.copy(played = true)).filamentFraction)
        assertEquals(0.25f, item.copy(userData = item.userData.copy(played = true, positionSeconds = 250.0)).filamentFraction)
    }

    @Test
    fun playerSubtitleNamesEpisodeOrYear() {
        val episode = testItem(type = MediaItemType.Episode, title = "Parents")
            .copy(seriesName = "Abbott Elementary", seasonNumber = 6, episodeNumber = 8)

        assertEquals("S6 E8, Parents", episode.playerSubtitle)
        assertEquals("2024", testItem().playerSubtitle)
    }

    @Test
    fun durationsUseHoursAndMinutes() {
        assertEquals("2 h 57 min", durationLabel(10_620.0))
        assertEquals("2 h", durationLabel(7_200.0))
        assertEquals("1 min", durationLabel(20.0))
    }

    @Test
    fun movieSearchLabelHasYearAndRuntime() {
        assertEquals("Movie, 2024, 2 h 57 min", testItem().copy(runtimeSeconds = 10_620.0).searchLabel)
    }

    @Test
    fun picksSayWhyTheyWereSuggested() {
        fun tag(suggestion: Suggestion?) = HomePick(testItem().copy(suggestion = suggestion), playTarget = null).tag

        assertEquals("Because you watched Superman", tag(Suggestion(SuggestionReason.Watched, "Superman")))
        assertEquals("More with Tom Hanks", tag(Suggestion(SuggestionReason.Actor, "Tom Hanks")))
        assertEquals("Suggested for you", tag(Suggestion(SuggestionReason.Watched)))
        assertEquals("From your library", tag(null))
    }
}
