package studio.gooofy.arclight.core.player

import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.StreamEndpoint

enum class PlaybackMethod { DirectPlay, Unsupported }

enum class VideoPath { DolbyVisionPassthrough, DolbyVisionConverted, BaseLayer, Plain }

sealed interface PlanReason {
    data class ContainerUnsupported(val container: String) : PlanReason
    data class VideoCodecUnsupported(val codec: String) : PlanReason
    data class AudioCodecUnsupported(val codec: String) : PlanReason
    data class DolbyVisionProfileUnsupported(val profile: Int) : PlanReason
    data class DolbyVisionConverted(val fromProfile: Int) : PlanReason
}

data class AudioTrack(
    val streamIndex: Int,
    val label: String,
    val isPlayable: Boolean,
)

data class SubtitleTrack(
    val streamIndex: Int,
    val label: String,
    val isForced: Boolean,
    val isExternal: Boolean,
    val endpoint: StreamEndpoint,
)

data class PlaybackPlan(
    val item: MediaItem,
    val version: MediaVersion,
    val method: PlaybackMethod,
    val videoPath: VideoPath,
    val endpoint: StreamEndpoint?,
    val startSeconds: Double,
    val audioTracks: List<AudioTrack>,
    val audioStreamIndex: Int?,
    val subtitleTracks: List<SubtitleTrack>,
    val subtitleStreamIndex: Int?,
    val reasons: List<PlanReason>,
)
