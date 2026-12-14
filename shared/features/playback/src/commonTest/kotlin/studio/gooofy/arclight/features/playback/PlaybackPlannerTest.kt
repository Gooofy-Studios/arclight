package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.DvProfile
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlanReason
import studio.gooofy.arclight.core.player.PlaybackMethod
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.VideoDecoderLimit
import studio.gooofy.arclight.core.player.VideoPath
import studio.gooofy.arclight.core.testing.appleCapabilities
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testStream
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaybackPlannerTest {
    private val planner = PlaybackPlanner()

    @Test
    fun profileEightPassesThrough() {
        val plan = plan(dv = DvProfile(8, 6, 1))

        assertEquals(PlaybackMethod.DirectPlay, plan.method)
        assertEquals(VideoPath.DolbyVisionPassthrough, plan.videoPath)
    }

    @Test
    fun profileSevenIsConvertedWhenTheEngineCan() {
        val plan = plan(dv = DvProfile(7, 6, 6))

        assertEquals(VideoPath.DolbyVisionConverted, plan.videoPath)
        assertEquals(listOf<PlanReason>(PlanReason.DolbyVisionConverted(7)), plan.reasons)
    }

    @Test
    fun profileEightFallsBackToBaseLayerWithoutDolbyVision() {
        val plan = plan(dv = DvProfile(8, 6, 1), capabilities = appleCapabilities.copy(dolbyVisionProfiles = emptySet()))

        assertEquals(PlaybackMethod.DirectPlay, plan.method)
        assertEquals(VideoPath.BaseLayer, plan.videoPath)
    }

    @Test
    fun profileFiveWithoutDolbyVisionIsTranscoded() {
        val plan = plan(dv = DvProfile(5, 6, 0), capabilities = appleCapabilities.copy(dolbyVisionProfiles = emptySet()))

        assertEquals(PlaybackMethod.Transcode, plan.method)
    }

    @Test
    fun unsupportedAudioIsTranscoded() {
        val plan = plan(audioCodec = "truehd")

        assertEquals(PlaybackMethod.Transcode, plan.method)
        assertEquals(listOf<PlanReason>(PlanReason.AudioCodecUnsupported("truehd")), plan.reasons)
    }

    @Test
    fun videoLargerThanTheDecoderIsTranscoded() {
        val plan = plan(video = uhdTenBit, capabilities = limitedTo(VideoDecoderLimit(1920, 1080, decodesTenBit = true)))

        assertEquals(PlaybackMethod.Transcode, plan.method)
        assertEquals(listOf<PlanReason>(PlanReason.VideoExceedsDecoder("hevc", 3840, 1606, 10)), plan.reasons)
    }

    @Test
    fun tenBitVideoNeedsATenBitDecoder() {
        val plan = plan(video = uhdTenBit, capabilities = limitedTo(VideoDecoderLimit(3840, 2160, decodesTenBit = false)))

        assertEquals(PlaybackMethod.Transcode, plan.method)
    }

    @Test
    fun videoWithinTheDecoderLimitPlaysDirectly() {
        val plan = plan(video = uhdTenBit, capabilities = limitedTo(VideoDecoderLimit(3840, 2160, decodesTenBit = true)))

        assertEquals(PlaybackMethod.DirectPlay, plan.method)
    }

    @Test
    fun originalQualityComesFirstWhenDirectPlayable() {
        val plan = plan(bitrate = 12_000_000)

        assertEquals(listOf("Original", "1080p · 10 Mbps", "720p · 4 Mbps", "480p · 1.5 Mbps"), plan.qualities.map { it.label })
    }

    @Test
    fun transcodedPlanOffersOnlyConvertedQualities() {
        val plan = plan(audioCodec = "truehd")

        assertEquals(QualityOption("1080p · 20 Mbps", 20_000_000, 1080), plan.qualities.first())
        assertTrue(plan.qualities.none { it.isOriginal })
    }

    @Test
    fun lowBitrateSourceStillGetsTheLowestQuality() {
        val plan = plan(audioCodec = "truehd", bitrate = 1_000_000)

        assertEquals(listOf("480p · 1.5 Mbps"), plan.qualities.map { it.label })
    }

    @Test
    fun defaultAudioSkipsUnplayableDefaultTrack() {
        val version = testVersion(
            streams = listOf(
                testStream(0, StreamType.Video, "hevc"),
                testStream(1, StreamType.Audio, "truehd", isDefault = true),
                testStream(2, StreamType.Audio, "eac3", isDefault = false),
            ),
        )

        val plan = planner.plan(testItem(), version, emptyMap(), appleCapabilities)

        assertEquals(2, plan.audioStreamIndex)
        assertEquals(listOf(false, true), plan.audioTracks.map { it.isPlayable })
    }

    private val uhdTenBit = testStream(0, StreamType.Video, "hevc", width = 3840, height = 1606, bitDepth = 10)

    private fun limitedTo(limit: VideoDecoderLimit) = appleCapabilities.copy(videoLimits = mapOf("hevc" to limit))

    private fun plan(
        dv: DvProfile? = null,
        audioCodec: String = "eac3",
        bitrate: Long? = null,
        capabilities: DeviceCapabilities = appleCapabilities,
        video: MediaStream = testStream(0, StreamType.Video, "hevc", dv),
    ) = planner.plan(
        testItem(),
        testVersion(bitrate = bitrate, streams = listOf(video, testStream(1, StreamType.Audio, audioCodec))),
        emptyMap(),
        capabilities,
    )
}
