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
import studio.gooofy.arclight.core.player.SubtitleTrack
import studio.gooofy.arclight.core.player.VideoPath

class PlaybackPlanner {
    fun plan(
        item: MediaItem,
        version: MediaVersion,
        endpoint: StreamEndpoint,
        subtitleEndpoints: Map<Int, StreamEndpoint>,
        capabilities: DeviceCapabilities,
    ): PlaybackPlan {
        val reasons = mutableListOf<PlanReason>()
        val videoPath = version.video?.let { videoPath(it, capabilities, reasons) } ?: VideoPath.Plain
        checkContainer(version, capabilities, reasons)
        checkAudio(version, capabilities, reasons)
        val playable = reasons.none { it.blocksDirectPlay }
        val audioTracks = audioTracks(version, capabilities)
        val subtitleTracks = subtitleTracks(version, subtitleEndpoints)
        return PlaybackPlan(
            item = item,
            version = version,
            method = if (playable) PlaybackMethod.DirectPlay else PlaybackMethod.Unsupported,
            videoPath = videoPath,
            endpoint = endpoint.takeIf { playable },
            startSeconds = item.userData.positionSeconds,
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

    private fun checkContainer(version: MediaVersion, capabilities: DeviceCapabilities, reasons: MutableList<PlanReason>) {
        if (version.container !in capabilities.containers) reasons += PlanReason.ContainerUnsupported(version.container)
    }

    private fun checkAudio(version: MediaVersion, capabilities: DeviceCapabilities, reasons: MutableList<PlanReason>) {
        val audio = version.audio
        if (audio.isNotEmpty() && audio.none { it.codec in capabilities.audioCodecs }) {
            reasons += PlanReason.AudioCodecUnsupported(audio.first().codec)
        }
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
    }
}
