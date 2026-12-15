package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.Conversion
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.testing.appleCapabilities
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testStream
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.domain.conversion
import kotlin.test.Test
import kotlin.test.assertEquals

class ConversionsTest {
    @Test
    fun remuxKeepsTheVideoAndConvertsUnplayableSurroundAudioToFivePointOne() {
        val plan = plan(audioCodec = "truehd", channels = 8)

        val conversion = conversion(plan, QualityOption.OriginalVideo, audioStreamIndex = 1, burnedSubtitleIndex = null)

        assertEquals(Conversion(maxBitrate = null, maxHeight = null, copiedVideoCodec = "hevc", audioChannels = 6), conversion)
    }

    @Test
    fun remuxForAContainerProblemCopiesPlayableAudio() {
        val plan = plan(audioCodec = "eac3", channels = 6, container = "avi")

        val conversion = conversion(plan, QualityOption.OriginalVideo, audioStreamIndex = 1, burnedSubtitleIndex = null)

        assertEquals("hevc", conversion.copiedVideoCodec)
        assertEquals("eac3", conversion.copiedAudioCodec)
    }

    @Test
    fun burningSubtitlesDuringRemuxConvertsTheVideo() {
        val plan = plan(audioCodec = "truehd")

        val conversion = conversion(plan, QualityOption.OriginalVideo, audioStreamIndex = 1, burnedSubtitleIndex = 2)

        assertEquals(Conversion(maxBitrate = 20_000_000, maxHeight = null), conversion)
    }

    @Test
    fun convertedQualitiesNeverCopy() {
        val plan = plan(audioCodec = "truehd")
        val quality = QualityOption("720p · 4 Mbps", maxBitrate = 4_000_000, maxHeight = 720)

        assertEquals(Conversion(maxBitrate = 4_000_000, maxHeight = 720), conversion(plan, quality, audioStreamIndex = 1, burnedSubtitleIndex = null))
    }

    private fun plan(audioCodec: String, channels: Int = 2, container: String = "mkv") = PlaybackPlanner().plan(
        testItem(),
        testVersion(container = container, streams = listOf(testStream(0, StreamType.Video, "hevc"), testStream(1, StreamType.Audio, audioCodec, channels = channels))),
        emptyMap(),
        appleCapabilities,
    )
}
