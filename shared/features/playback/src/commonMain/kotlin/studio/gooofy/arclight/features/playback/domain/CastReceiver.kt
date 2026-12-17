package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.VideoDecoderLimit

enum class CastProtocol(val capabilities: DeviceCapabilities) {
    AirPlay(
        DeviceCapabilities(
            containers = emptySet(),
            videoCodecs = setOf("h264", "hevc"),
            videoLimits = emptyMap(),
            audioCodecs = setOf("aac", "ac3", "eac3", "mp3"),
            dolbyVisionProfiles = emptySet(),
            convertsProfileSeven = false,
            streamCopyVideoCodecs = setOf("h264", "hevc"),
        ),
    ),
    GoogleCast(
        DeviceCapabilities(
            containers = setOf("mp4", "m4v", "mov"),
            videoCodecs = setOf("h264"),
            videoLimits = mapOf("h264" to VideoDecoderLimit(maxWidth = 1920, maxHeight = 1080, decodesTenBit = false)),
            audioCodecs = setOf("aac", "mp3"),
            dolbyVisionProfiles = emptySet(),
            convertsProfileSeven = false,
            streamCopyVideoCodecs = setOf("h264"),
        ),
    ),
}

data class CastReceiver(val name: String, val type: CastProtocol)

fun PlaybackPlan.forReceiver(type: CastProtocol): PlaybackPlan {
    val copiesVideo = version.video?.codec in type.capabilities.streamCopyVideoCodecs
    if (!qualities.first().isOriginal || !copiesVideo) return this
    return copy(qualities = listOf(qualities.first(), QualityOption.OriginalVideo) + qualities.drop(1))
}

fun castQuality(plan: PlaybackPlan, requested: QualityOption, audioStreamIndex: Int?): QualityOption {
    val playsWholeFile = audioStreamIndex == plan.defaultAudioIndex
    return if (requested.isOriginal && !playsWholeFile) plan.qualities.first { !it.isOriginal } else requested
}

private val PlaybackPlan.defaultAudioIndex: Int?
    get() = (version.audio.firstOrNull { it.isDefault } ?: version.audio.firstOrNull())?.index
