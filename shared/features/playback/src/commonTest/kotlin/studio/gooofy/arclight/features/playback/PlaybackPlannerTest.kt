package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.DvProfile
import studio.gooofy.arclight.core.model.HdrFormat
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlanReason
import studio.gooofy.arclight.core.player.PlaybackMethod
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.StreamDelivery
import studio.gooofy.arclight.core.player.VideoDecoderLimit
import studio.gooofy.arclight.core.player.VideoPath
import studio.gooofy.arclight.core.testing.appleCapabilities
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testStream
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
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
    fun profileSevenPlaysTheHdr10BaseLayerWhenPreferred() {
        val plan = plan(dv = DvProfile(7, 6, 6), prefersHdr10 = true)

        assertEquals(VideoPath.BaseLayer, plan.videoPath)
        assertEquals(PlaybackMethod.DirectPlay, plan.method)
        assertEquals(listOf<PlanReason>(PlanReason.Hdr10Preferred(7)), plan.reasons)
    }

    @Test
    fun preferringHdr10KeepsProfileEightInDolbyVision() {
        val plan = plan(dv = DvProfile(8, 6, 1), prefersHdr10 = true)

        assertEquals(VideoPath.DolbyVisionPassthrough, plan.videoPath)
    }

    @Test
    fun onlyProfileSevenConversionsOfferTheChoice() {
        val convert = testVersion(streams = listOf(testStream(0, StreamType.Video, "hevc", DvProfile(7, 6, 6))))
        val passthrough = testVersion(streams = listOf(testStream(0, StreamType.Video, "hevc", DvProfile(8, 6, 1))))

        assertTrue(planner.convertsDolbyVision(convert, appleCapabilities))
        assertEquals(false, planner.convertsDolbyVision(passthrough, appleCapabilities))
        assertEquals(false, planner.convertsDolbyVision(convert, appleCapabilities.copy(convertsProfileSeven = false)))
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

        assertEquals(
            listOf("Original", "1080p · 10 Mbps", "1080p · 8 Mbps", "1080p · 6 Mbps", "720p · 4 Mbps", "720p · 3 Mbps", "480p · 1.5 Mbps", "360p · 0.4 Mbps"),
            plan.qualities.map { it.label },
        )
    }

    @Test
    fun unsupportedAudioOffersTheOriginalVideoFirst() {
        val plan = plan(audioCodec = "truehd")

        assertEquals(QualityOption.OriginalVideo, plan.qualities.first())
        assertEquals(QualityOption("1080p · 20 Mbps", 20_000_000, 1080), plan.qualities[1])
        assertTrue(plan.qualities.none { it.isOriginal })
    }

    @Test
    fun videoTheDeviceCantCopyOffersOnlyConvertedQualities() {
        val plan = plan(audioCodec = "truehd", capabilities = appleCapabilities.copy(streamCopyVideoCodecs = setOf("h264")))

        assertEquals(QualityOption("1080p · 20 Mbps", 20_000_000, 1080), plan.qualities.first())
    }

    @Test
    fun videoProblemsOfferOnlyConvertedQualities() {
        val plan = plan(video = uhdTenBit, capabilities = limitedTo(VideoDecoderLimit(1920, 1080, decodesTenBit = true)))

        assertTrue(plan.qualities.none { it.delivery != StreamDelivery.Convert })
    }

    @Test
    fun lowBitrateSourceStillGetsTheLowestQuality() {
        val plan = plan(audioCodec = "truehd", bitrate = 1_000_000)

        assertEquals(listOf("Original video", "360p · 0.4 Mbps"), plan.qualities.map { it.label })
    }

    @Test
    fun lowBitrateHevcKeepsItsResolutionWhenConverted() {
        val plan = plan(video = tenBit("hevc", 1920, 1080), bitrate = 2_500_000, capabilities = eightBitOnly)

        assertEquals(
            listOf("1080p · 6 Mbps", "720p · 4 Mbps", "720p · 3 Mbps", "480p · 1.5 Mbps", "360p · 0.4 Mbps"),
            plan.qualities.map { it.label },
        )
    }

    @Test
    fun lowBitrateAv1KeepsItsResolutionWhenConverted() {
        assertEquals("1080p · 6 Mbps", convertedQuality(tenBit("av1", 1920, 1080), bitrate = 1_800_000))
    }

    @Test
    fun widescreenVideoCountsAsItsFullFrameHeight() {
        assertEquals("1080p · 6 Mbps", convertedQuality(tenBit("hevc", 1920, 800), bitrate = 2_500_000))
        assertEquals("720p · 3 Mbps", convertedQuality(tenBit("hevc", 1280, 534), bitrate = 1_000_000))
    }

    @Test
    fun efficientCodecsGetMoreBitrateWhenConverted() {
        assertEquals("1080p · 12 Mbps", convertedQuality(tenBit("hevc", 1920, 1080), bitrate = 8_000_000))
        assertEquals("1080p · 6 Mbps", convertedQuality(tenBit("h264", 1920, 1080), bitrate = 8_000_000))
    }

    @Test
    fun uhdVideoIsConvertedToFullHd() {
        assertEquals("1080p · 20 Mbps", convertedQuality(uhdTenBit, bitrate = 60_000_000))
        assertEquals("1080p · 8 Mbps", convertedQuality(uhdTenBit, bitrate = 5_000_000))
    }

    @Test
    fun hdVideoIsNeverConvertedAboveItsResolution() {
        assertEquals("720p · 3 Mbps", convertedQuality(tenBit("hevc", 1280, 720), bitrate = 1_000_000))
        assertEquals("720p · 4 Mbps", convertedQuality(tenBit("hevc", 1280, 720), bitrate = 10_000_000))
    }

    @Test
    fun standardDefinitionVideoIsConvertedByItsBitrate() {
        assertEquals("480p · 1.5 Mbps", convertedQuality(tenBit("hevc", 640, 480), bitrate = 800_000))
        assertEquals("720p · 4 Mbps", convertedQuality(testStream(0, StreamType.Video, "mpeg2video", width = 720, height = 480), bitrate = 6_000_000))
    }

    @Test
    fun lowBitrateFilesThatPlayDirectlyKeepTheDataSavingQualities() {
        val plan = plan(video = tenBit("hevc", 1920, 1080), bitrate = 2_500_000)

        assertEquals(listOf("Original", "480p · 1.5 Mbps", "360p · 0.4 Mbps"), plan.qualities.map { it.label })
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

    @Test
    fun atmosTheReceiverTakesWinsOverAtmosThatNeedsDecoding() {
        val version = testVersion(
            streams = listOf(
                testStream(1, StreamType.Audio, "truehd", language = "eng", channels = 8, isAtmos = true),
                testStream(2, StreamType.Audio, "eac3", language = "eng", channels = 6, isAtmos = true, isDefault = false),
            ),
        )
        val decodesAll = appleCapabilities.copy(audioCodecs = setOf("truehd", "eac3"))
        fun pick(capabilities: DeviceCapabilities) =
            planner.plan(testItem(), version, emptyMap(), capabilities, audioLanguage = AudioLanguage.find("en")).audioStreamIndex

        assertEquals(1, pick(decodesAll))
        assertEquals(2, pick(decodesAll.copy(passthroughAudioCodecs = setOf("eac3"))))
        assertEquals(1, pick(decodesAll.copy(passthroughAudioCodecs = setOf("eac3", "truehd"))))
    }

    @Test
    fun audioPrefersTheChosenLanguageThenAtmosThenChannels() {
        val version = testVersion(
            streams = listOf(
                testStream(0, StreamType.Video, "hevc"),
                testStream(1, StreamType.Audio, "eac3", language = "eng", channels = 6, isAtmos = true),
                testStream(2, StreamType.Audio, "ac3", language = "ara", channels = 2, isDefault = false),
                testStream(3, StreamType.Audio, "eac3", language = "ara", channels = 6, isDefault = false),
                testStream(4, StreamType.Audio, "eac3", language = "ara", channels = 8, isAtmos = true, isDefault = false),
            ),
        )

        val plan = planner.plan(testItem(), version, emptyMap(), appleCapabilities, AudioLanguage.find("ar"))

        assertEquals(4, plan.audioStreamIndex)
    }

    @Test
    fun audioFallsBackToTheServerDefaultWithoutALanguageMatch() {
        val version = testVersion(
            streams = listOf(
                testStream(0, StreamType.Video, "hevc"),
                testStream(1, StreamType.Audio, "ac3", language = "eng", isDefault = false),
                testStream(2, StreamType.Audio, "eac3", language = "eng", isDefault = true),
            ),
        )

        val plan = planner.plan(testItem(), version, emptyMap(), appleCapabilities, AudioLanguage.find("ja"))

        assertEquals(2, plan.audioStreamIndex)
    }

    @Test
    fun bestVersionIsTheSharpestOneThatPlaysDirectly() {
        val uhd = testVersion("uhd", streams = listOf(uhdTenBit, eac3))
        val hd = testVersion("hd", streams = listOf(testStream(0, StreamType.Video, "hevc", width = 1920, height = 800), eac3))
        val item = testItem(versions = listOf(hd, uhd))

        assertEquals(uhd, planner.bestVersion(item, appleCapabilities))
        assertEquals(hd, planner.bestVersion(item, limitedTo(VideoDecoderLimit(1920, 1080, decodesTenBit = true))))
    }

    @Test
    fun bestVersionPrefersDolbyVisionAtTheSameResolution() {
        val hdr = testVersion("hdr", streams = listOf(testStream(0, StreamType.Video, "hevc", width = 3840, hdrFormat = HdrFormat.HDR10), eac3))
        val dv = testVersion("dv", streams = listOf(testStream(0, StreamType.Video, "hevc", DvProfile(8, 6, 1), width = 3840), eac3))

        assertEquals(dv, planner.bestVersion(testItem(versions = listOf(hdr, dv)), appleCapabilities))
    }

    @Test
    fun bestVersionFallsBackToTheFirstWhenNoneDirectPlay() {
        val first = testVersion("first", streams = listOf(testStream(0, StreamType.Video, "hevc"), testStream(1, StreamType.Audio, "truehd")))
        val second = testVersion("second", streams = listOf(testStream(0, StreamType.Video, "hevc"), testStream(1, StreamType.Audio, "dts")))

        assertEquals(first, planner.bestVersion(testItem(versions = listOf(first, second)), appleCapabilities))
    }

    @Test
    fun versionsAreLabelledByNameOrPicture() {
        val named = testVersion("cut", name = "Director's Cut")
        val dv = testVersion("dv", streams = listOf(testStream(0, StreamType.Video, "hevc", DvProfile(8, 6, 1), width = 3840), eac3))
        val plain = testVersion("hd", streams = listOf(testStream(0, StreamType.Video, "h264", width = 1920)))

        val plan = planner.plan(testItem(versions = listOf(named, dv, plain)), named, emptyMap(), appleCapabilities)

        assertEquals(listOf("4K Dolby Vision", "1080p", "Director's Cut"), plan.versions.map { it.label })
    }

    @Test
    fun imageSubtitlesAreOfferedAlongsideText() {
        val version = testVersion(
            streams = listOf(
                testStream(0, StreamType.Video, "hevc"),
                testStream(1, StreamType.Subtitle, "srt", language = "eng", isTextSubtitle = true),
                testStream(2, StreamType.Subtitle, "pgssub", language = "eng", isForced = true),
                testStream(3, StreamType.Subtitle, "dvdsub", language = "fre"),
            ),
        )

        val plan = planner.plan(testItem(versions = listOf(version)), version, mapOf(1 to StreamEndpoint("srt", emptyMap())), appleCapabilities)

        assertEquals(listOf("eng SRT", "eng PGS", "fre VobSub"), plan.subtitleTracks.map { it.label })
        assertEquals(listOf(false, true, true), plan.subtitleTracks.map { it.isImage })
        assertEquals(2, plan.subtitleStreamIndex)
    }

    private val eac3 = testStream(1, StreamType.Audio, "eac3")

    private val uhdTenBit = testStream(0, StreamType.Video, "hevc", width = 3840, height = 1606, bitDepth = 10)

    private val eightBitOnly = VideoDecoderLimit(3840, 2160, decodesTenBit = false).let { limit ->
        appleCapabilities.copy(videoLimits = mapOf("hevc" to limit, "h264" to limit))
    }

    private fun tenBit(codec: String, width: Int, height: Int) =
        testStream(0, StreamType.Video, codec, width = width, height = height, bitDepth = 10)

    private fun convertedQuality(video: MediaStream, bitrate: Long) =
        plan(video = video, bitrate = bitrate, capabilities = eightBitOnly).qualities.first().label

    private fun limitedTo(limit: VideoDecoderLimit) = appleCapabilities.copy(videoLimits = mapOf("hevc" to limit))

    private fun plan(
        dv: DvProfile? = null,
        audioCodec: String = "eac3",
        bitrate: Long? = null,
        capabilities: DeviceCapabilities = appleCapabilities,
        video: MediaStream = testStream(0, StreamType.Video, "hevc", dv),
        prefersHdr10: Boolean = false,
    ) = planner.plan(
        testItem(),
        testVersion(bitrate = bitrate, streams = listOf(video, testStream(1, StreamType.Audio, audioCodec))),
        emptyMap(),
        capabilities,
        prefersHdr10 = prefersHdr10,
    )
}
