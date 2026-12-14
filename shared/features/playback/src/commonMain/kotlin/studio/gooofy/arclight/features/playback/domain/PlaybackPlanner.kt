package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.player.AudioTrack
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlanReason
import studio.gooofy.arclight.core.player.PlaybackMethod
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.SubtitleTrack
import studio.gooofy.arclight.core.player.VideoDecoderLimit
import studio.gooofy.arclight.core.player.VideoPath

class PlaybackPlanner {
    fun plan(
        item: MediaItem,
        version: MediaVersion,
        subtitleEndpoints: Map<Int, StreamEndpoint>,
        capabilities: DeviceCapabilities,
    ): PlaybackPlan {
        val reasons = mutableListOf<PlanReason>()
        val videoPath = version.video?.let { videoPath(it, capabilities, reasons) } ?: VideoPath.Plain
        version.video?.let { checkVideoDecoder(it, capabilities, reasons) }
        checkContainer(version, capabilities, reasons)
        checkAudio(version, capabilities, reasons)
        val isDirectPlayable = reasons.none { it.blocksDirectPlay }
        val audioTracks = audioTracks(version, capabilities)
        val subtitleTracks = subtitleTracks(version, subtitleEndpoints)
        return PlaybackPlan(
            item = item,
            version = version,
            method = if (isDirectPlayable) PlaybackMethod.DirectPlay else PlaybackMethod.Transcode,
            videoPath = videoPath,
            startSeconds = item.userData.positionSeconds,
            qualities = qualities(version, isDirectPlayable),
            audioTracks = audioTracks,
            audioStreamIndex = defaultAudioIndex(version, audioTracks),
            subtitleTracks = subtitleTracks,
            subtitleStreamIndex = subtitleTracks.firstOrNull { it.isForced }?.streamIndex,
            reasons = reasons,
        )
    }

    private fun videoPath(video: MediaStream, capabilities: DeviceCapabilities, reasons: MutableList<PlanReason>): VideoPath {
        if (video.codec !in capabilities.videoCodecs) reasons += PlanReason.VideoCodecUnsupported(video.codec)
        val profile = video.dvProfile?.profile ?: return VideoPath.Plain
        return when {
            profile in capabilities.dolbyVisionProfiles -> VideoPath.DolbyVisionPassthrough
            profile == 7 && capabilities.convertsProfileSeven -> VideoPath.DolbyVisionConverted.also {
                reasons += PlanReason.DolbyVisionConverted(profile)
            }
            video.dvProfile?.compatibilityId in HDR_BASE_LAYERS -> VideoPath.BaseLayer.also {
                reasons += PlanReason.DolbyVisionProfileUnsupported(profile)
            }
            else -> VideoPath.Plain.also { reasons += PlanReason.DolbyVisionProfileUnsupported(profile) }
        }
    }

    private fun checkVideoDecoder(video: MediaStream, capabilities: DeviceCapabilities, reasons: MutableList<PlanReason>) {
        val limit = capabilities.videoLimits[video.codec] ?: return
        if (!limit.allows(video)) reasons += PlanReason.VideoExceedsDecoder(video.codec, video.width, video.height, video.bitDepth)
    }

    private fun VideoDecoderLimit.allows(video: MediaStream): Boolean =
        (video.width ?: 0) <= maxWidth && (video.height ?: 0) <= maxHeight && (decodesTenBit || (video.bitDepth ?: 8) <= 8)

    private fun checkContainer(version: MediaVersion, capabilities: DeviceCapabilities, reasons: MutableList<PlanReason>) {
        if (version.container !in capabilities.containers) reasons += PlanReason.ContainerUnsupported(version.container)
    }

    private fun checkAudio(version: MediaVersion, capabilities: DeviceCapabilities, reasons: MutableList<PlanReason>) {
        val audio = version.audio
        if (audio.isNotEmpty() && audio.none { it.codec in capabilities.audioCodecs }) {
            reasons += PlanReason.AudioCodecUnsupported(audio.first().codec)
        }
    }

    private fun qualities(version: MediaVersion, isDirectPlayable: Boolean): List<QualityOption> {
        val sourceBitrate = version.bitrate ?: Long.MAX_VALUE
        val converted = TRANSCODE_QUALITIES.filter { it.maxBitrate!! < sourceBitrate }.ifEmpty { listOf(TRANSCODE_QUALITIES.last()) }
        return if (isDirectPlayable) listOf(QualityOption.Original) + converted else converted
    }

    private fun audioTracks(version: MediaVersion, capabilities: DeviceCapabilities): List<AudioTrack> =
        version.audio.map { AudioTrack(it.index, it.label, isPlayable = it.codec in capabilities.audioCodecs) }

    private fun defaultAudioIndex(version: MediaVersion, tracks: List<AudioTrack>): Int? {
        val playable = tracks.filter { it.isPlayable }.map { it.streamIndex }.toSet()
        val candidates = version.audio.filter { it.index in playable }
        return (candidates.firstOrNull { it.isDefault } ?: candidates.firstOrNull())?.index
    }

    private fun subtitleTracks(version: MediaVersion, endpoints: Map<Int, StreamEndpoint>): List<SubtitleTrack> =
        version.textSubtitles.mapNotNull { stream ->
            endpoints[stream.index]?.let { SubtitleTrack(stream.index, stream.label, stream.isForced, stream.isExternal, it) }
        }

    private val MediaStream.label: String
        get() = title ?: listOfNotNull(language, codec.uppercase()).joinToString(" ")

    private val PlanReason.blocksDirectPlay: Boolean
        get() = when (this) {
            is PlanReason.DolbyVisionConverted -> false
            is PlanReason.DolbyVisionProfileUnsupported -> profileHasNoFallback
            else -> true
        }

    private val PlanReason.DolbyVisionProfileUnsupported.profileHasNoFallback: Boolean
        get() = profile == 5

    private companion object {
        val HDR_BASE_LAYERS = setOf(1, 2, 4, 6)
        val TRANSCODE_QUALITIES = listOf(
            QualityOption("1080p · 20 Mbps", maxBitrate = 20_000_000, maxHeight = 1080),
            QualityOption("1080p · 10 Mbps", maxBitrate = 10_000_000, maxHeight = 1080),
            QualityOption("720p · 4 Mbps", maxBitrate = 4_000_000, maxHeight = 720),
            QualityOption("480p · 1.5 Mbps", maxBitrate = 1_500_000, maxHeight = 480),
        )
    }
}
