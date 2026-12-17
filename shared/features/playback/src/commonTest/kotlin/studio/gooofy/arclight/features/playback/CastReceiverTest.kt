package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testStream
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.features.playback.domain.CastProtocol
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.domain.castQuality
import studio.gooofy.arclight.features.playback.domain.forReceiver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CastReceiverTest {
    private val compatibleVersion = testVersion(
        container = "mp4",
        streams = listOf(
            testStream(0, StreamType.Video, "h264", width = 1920, height = 1080, bitDepth = 8),
            testStream(1, StreamType.Audio, "aac"),
            testStream(2, StreamType.Audio, "aac", isDefault = false),
        ),
    )

    @Test
    fun googleCastPlaysCompatibleFilesDirectly() {
        assertTrue(plan(CastProtocol.GoogleCast).qualities.first().isOriginal)
    }

    @Test
    fun googleCastConvertsFourK() {
        val version = testVersion(container = "mp4", streams = listOf(testStream(0, StreamType.Video, "h264", width = 3840, height = 2160)))

        assertFalse(plan(CastProtocol.GoogleCast, version).qualities.first().isOriginal)
    }

    @Test
    fun airPlayKeepsTheOriginalVideoThroughTheServer() {
        assertEquals(QualityOption.OriginalVideo, plan(CastProtocol.AirPlay).qualities.first())
    }

    @Test
    fun directPlayKeepsTheDefaultAudio() {
        val plan = plan(CastProtocol.GoogleCast)

        assertEquals(QualityOption.Original, castQuality(plan, QualityOption.Original, audioStreamIndex = 1))
    }

    @Test
    fun castingOffersTheOriginalVideoAfterTheFile() {
        assertEquals(listOf(QualityOption.Original, QualityOption.OriginalVideo), plan(CastProtocol.GoogleCast).qualities.take(2))
    }

    @Test
    fun anotherAudioTrackKeepsTheOriginalVideo() {
        val plan = plan(CastProtocol.GoogleCast)

        assertEquals(QualityOption.OriginalVideo, castQuality(plan, QualityOption.Original, audioStreamIndex = 2))
    }

    @Test
    fun convertedQualitiesStayAsChosen() {
        val plan = plan(CastProtocol.GoogleCast)

        assertEquals(plan.qualities[2], castQuality(plan, plan.qualities[2], audioStreamIndex = 2))
    }

    private fun plan(protocol: CastProtocol, version: MediaVersion = compatibleVersion) =
        PlaybackPlanner().plan(testItem(versions = listOf(version)), version, emptyMap(), protocol.capabilities).forReceiver(protocol)
}
