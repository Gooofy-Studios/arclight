package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.DvProfile
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.model.UserData
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlanReason
import studio.gooofy.arclight.core.player.PlaybackMethod
import studio.gooofy.arclight.core.player.VideoPath
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackPlannerTest {
    private val planner = PlaybackPlanner()
    private val apple = DeviceCapabilities(
        containers = setOf("mkv", "mp4"),
        videoCodecs = setOf("hevc", "h264"),
        audioCodecs = setOf("eac3", "ac3", "aac"),
        dolbyVisionProfiles = setOf(5, 8),
        convertsProfileSeven = true,
    )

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
        val plan = plan(dv = DvProfile(8, 6, 1), capabilities = apple.copy(dolbyVisionProfiles = emptySet()))

        assertEquals(PlaybackMethod.DirectPlay, plan.method)
        assertEquals(VideoPath.BaseLayer, plan.videoPath)
    }

    @Test
    fun profileFiveWithoutDolbyVisionCannotDirectPlay() {
        val plan = plan(dv = DvProfile(5, 6, 0), capabilities = apple.copy(dolbyVisionProfiles = emptySet()))

        assertEquals(PlaybackMethod.Unsupported, plan.method)
    }

    @Test
    fun trueHdOnlyAudioCannotDirectPlayYet() {
        val plan = plan(audioCodec = "truehd")

        assertEquals(PlaybackMethod.Unsupported, plan.method)
        assertEquals(listOf<PlanReason>(PlanReason.AudioCodecUnsupported("truehd")), plan.reasons)
    }

    @Test
    fun defaultAudioSkipsUnplayableDefaultTrack() {
        val version = MediaVersion(
            id = VersionId("v"), name = null, container = "mkv", sizeBytes = null, bitrate = null,
            streams = listOf(
                stream(0, StreamType.Video, "hevc", null),
                stream(1, StreamType.Audio, "truehd", null, isDefault = true),
                stream(2, StreamType.Audio, "eac3", null, isDefault = false),
            ),
        )

        val plan = planner.plan(item, version, StreamEndpoint("http://server/stream.mkv", emptyMap()), emptyMap(), apple)

        assertEquals(2, plan.audioStreamIndex)
        assertEquals(listOf(false, true), plan.audioTracks.map { it.isPlayable })
    }

    private fun plan(dv: DvProfile? = null, audioCodec: String = "eac3", capabilities: DeviceCapabilities = apple) =
        planner.plan(item, version(dv, audioCodec), StreamEndpoint("http://server/stream.mkv", emptyMap()), emptyMap(), capabilities)

    private val item = MediaItem(
        id = ItemId("1"), sourceId = SourceId("s"), type = MediaItemType.Movie, title = "Film", year = 2024,
        overview = null, posterUrl = null, backdropUrl = null, userData = UserData(false, 0.0), versions = emptyList(),
    )

    private fun version(dv: DvProfile?, audioCodec: String) = MediaVersion(
        id = VersionId("v"), name = null, container = "mkv", sizeBytes = null, bitrate = null,
        streams = listOf(stream(0, StreamType.Video, "hevc", dv), stream(1, StreamType.Audio, audioCodec, null)),
    )

    private fun stream(index: Int, type: StreamType, codec: String, dv: DvProfile?, isDefault: Boolean = true) = MediaStream(
        index = index, type = type, codec = codec, language = null, title = null, width = null, height = null,
        dvProfile = dv, hdrFormat = null, channels = null, isAtmos = false, isDefault = isDefault, isForced = false,
        isExternal = false, isTextSubtitle = false,
    )
}
