package studio.gooofy.arclight.core.player

import studio.gooofy.arclight.core.model.Conversion
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.model.SubtitleFormat
import studio.gooofy.arclight.core.model.VersionId

enum class PlaybackMethod { DirectPlay, Transcode }

enum class VideoPath { DolbyVisionPassthrough, DolbyVisionConverted, BaseLayer, Plain }

sealed interface PlanReason {
    data class ContainerUnsupported(val container: String) : PlanReason
    data class VideoCodecUnsupported(val codec: String) : PlanReason
    data class VideoExceedsDecoder(val codec: String, val width: Int?, val height: Int?, val bitDepth: Int?) : PlanReason
    data class AudioCodecUnsupported(val codec: String) : PlanReason
    data class DolbyVisionProfileUnsupported(val profile: Int) : PlanReason
    data class DolbyVisionConverted(val fromProfile: Int) : PlanReason
    data class Hdr10Preferred(val fromProfile: Int) : PlanReason
}

data class AudioTrack(
    val streamIndex: Int,
    val label: String,
    val isPlayable: Boolean,
    val isPassedThrough: Boolean = false,
)

data class SubtitleTrack(
    val streamIndex: Int,
    val label: String,
    val isForced: Boolean,
    val isExternal: Boolean,
    val delivery: SubtitleDelivery,
) {
    val isImage: Boolean get() = delivery == SubtitleDelivery.Image
}

sealed interface SubtitleDelivery {
    data class Text(val format: SubtitleFormat, val endpoint: StreamEndpoint) : SubtitleDelivery
    data object Image : SubtitleDelivery
}

data class VersionOption(
    val id: VersionId,
    val label: String,
    val sourceId: SourceId,
    val itemId: ItemId,
    val detail: String = "",
    val isBest: Boolean = false,
) {
    fun isOn(item: MediaItem): Boolean = sourceId == item.sourceId && itemId == item.id
}

enum class StreamDelivery { Direct, Remux, Convert }

data class QualityOption(
    val label: String,
    val maxBitrate: Long?,
    val maxHeight: Int?,
    val delivery: StreamDelivery = StreamDelivery.Convert,
) {
    val isOriginal: Boolean get() = delivery == StreamDelivery.Direct

    companion object {
        val Original = QualityOption("Original", maxBitrate = null, maxHeight = null, StreamDelivery.Direct)
        val OriginalVideo = QualityOption("Original video", maxBitrate = null, maxHeight = null, StreamDelivery.Remux)
    }
}

data class PlaybackStream(
    val endpoint: StreamEndpoint,
    val quality: QualityOption,
    val startSeconds: Double,
    val audioStreamIndex: Int?,
    val burnedSubtitleIndex: Int? = null,
    val conversion: Conversion? = null,
) {
    val isTranscoded: Boolean get() = !quality.isOriginal
    val copiesVideo: Boolean get() = conversion?.copiesVideo == true
}

data class PlaybackPlan(
    val item: MediaItem,
    val version: MediaVersion,
    val versions: List<VersionOption>,
    val method: PlaybackMethod,
    val videoPath: VideoPath,
    val startSeconds: Double,
    val qualities: List<QualityOption>,
    val audioTracks: List<AudioTrack>,
    val audioStreamIndex: Int?,
    val subtitleTracks: List<SubtitleTrack>,
    val subtitleStreamIndex: Int?,
    val reasons: List<PlanReason>,
) {
    val selectedVersion: VersionOption get() = versions.first { it.id == version.id && it.isOn(item) }

    val prefersBaseLayer: Boolean get() = reasons.any { it is PlanReason.Hdr10Preferred }

    fun subtitleTrack(streamIndex: Int?): SubtitleTrack? = subtitleTracks.firstOrNull { it.streamIndex == streamIndex }
}
