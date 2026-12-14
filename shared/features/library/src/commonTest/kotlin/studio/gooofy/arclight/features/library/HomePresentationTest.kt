package studio.gooofy.arclight.features.library

import studio.gooofy.arclight.core.model.DvProfile
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testStream
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.features.library.presentation.HomeGreeting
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
}
