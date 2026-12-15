package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.HdrFormat
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.model.SubtitleFormat
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.AudioTrack
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlanReason
import studio.gooofy.arclight.core.player.PlaybackMethod
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.SubtitleDelivery
import studio.gooofy.arclight.core.player.SubtitleOption
import studio.gooofy.arclight.core.player.SubtitleTrack
import studio.gooofy.arclight.core.player.TrackChoices
import studio.gooofy.arclight.core.player.TrackSelection
import studio.gooofy.arclight.core.player.VideoDecoderLimit
import studio.gooofy.arclight.core.player.VersionOption
import studio.gooofy.arclight.core.player.VideoPath

class PlaybackPlanner {
    fun plan(
        item: MediaItem,
        version: MediaVersion,
        subtitleEndpoints: Map<Int, StreamEndpoint>,
        capabilities: DeviceCapabilities,
        audioLanguage: AudioLanguage? = null,
    ): PlaybackPlan {
        val assessment = assess(version, capabilities)
        val audioTracks = audioTracks(version, capabilities)
        val subtitleTracks = subtitleTracks(version, subtitleEndpoints)
        return PlaybackPlan(
            item = item,
            version = version,
            versions = versionOptions(item),
            method = if (assessment.isDirectPlayable) PlaybackMethod.DirectPlay else PlaybackMethod.Transcode,
            videoPath = assessment.videoPath,
            startSeconds = item.userData.positionSeconds,
            qualities = qualities(version, assessment.isDirectPlayable),
            audioTracks = audioTracks,
            audioStreamIndex = preferredAudioIndex(version, audioTracks, audioLanguage),
            subtitleTracks = subtitleTracks,
            subtitleStreamIndex = defaultSubtitleIndex(version),
            reasons = assessment.reasons,
        )
    }

    fun choices(item: MediaItem, capabilities: DeviceCapabilities, audioLanguage: AudioLanguage?, versionId: VersionId? = null): TrackChoices? {
        val version = item.versions.firstOrNull { it.id == versionId } ?: bestVersion(item, capabilities) ?: return null
        val audioTracks = audioTracks(version, capabilities)
        return TrackChoices(
            versions = versionOptions(item),
            audioTracks = audioTracks,
            subtitles = version.playableSubtitles.map { SubtitleOption(it.index, it.label) },
            selection = TrackSelection(version.id, preferredAudioIndex(version, audioTracks, audioLanguage), defaultSubtitleIndex(version)),
        )
    }

    fun bestVersion(item: MediaItem, capabilities: DeviceCapabilities): MediaVersion? = item.versions
        .map { it to assess(it, capabilities) }
        .filter { (_, assessment) -> assessment.isDirectPlayable }
        .maxWithOrNull(compareBy({ (version, _) -> version.video?.width ?: 0 }, { it.second.rangeRank }, { (version, _) -> version.bitrate ?: 0 }))
        ?.first
        ?: item.versions.firstOrNull()

    private fun assess(version: MediaVersion, capabilities: DeviceCapabilities): Assessment {
        val reasons = mutableListOf<PlanReason>()
        val videoPath = version.video?.let { videoPath(it, capabilities, reasons) } ?: VideoPath.Plain
        version.video?.let { checkVideoDecoder(it, capabilities, reasons) }
        checkContainer(version, capabilities, reasons)
        checkAudio(version, capabilities, reasons)
        return Assessment(videoPath, reasons, isHdr = version.video?.hdrFormat != null)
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

    private fun preferredAudioIndex(version: MediaVersion, tracks: List<AudioTrack>, language: AudioLanguage?): Int? {
        val playable = tracks.filter { it.isPlayable }.map { it.streamIndex }.toSet()
        val candidates = version.audio.filter { it.index in playable }
        val inLanguage = candidates.filter { language?.matches(it.language) == true }
        val best = inLanguage.maxWithOrNull(compareBy({ it.isAtmos }, { it.channels ?: 0 }, { it.isDefault }))
        return (best ?: candidates.firstOrNull { it.isDefault } ?: candidates.firstOrNull())?.index
    }

    private fun versionOptions(item: MediaItem): List<VersionOption> = item.versions.map { VersionOption(it.id, it.label) }

    private fun defaultSubtitleIndex(version: MediaVersion): Int? = version.playableSubtitles.firstOrNull { it.isForced }?.index

    private fun subtitleTracks(version: MediaVersion, endpoints: Map<Int, StreamEndpoint>): List<SubtitleTrack> =
        version.playableSubtitles.mapNotNull { stream ->
            val delivery = if (stream.isTextSubtitle) {
                endpoints[stream.index]?.let { SubtitleDelivery.Text(SubtitleFormat.forCodec(stream.codec), it) }
            } else {
                SubtitleDelivery.Image
            }
            delivery?.let { SubtitleTrack(stream.index, stream.label, stream.isForced, stream.isExternal, it) }
        }

    private val MediaVersion.playableSubtitles: List<MediaStream>
        get() = (textSubtitles + imageSubtitles).sortedBy { it.index }

    private val MediaStream.label: String
        get() = title ?: listOfNotNull(language, codecLabel).joinToString(" ")

    private val MediaStream.codecLabel: String
        get() = IMAGE_SUBTITLE_CODECS[codec.lowercase()] ?: codec.uppercase()

    private val MediaVersion.label: String
        get() = name?.takeIf { it.isNotBlank() }
            ?: video?.let { listOfNotNull(it.resolutionLabel, it.rangeLabel).joinToString(" ") }?.ifEmpty { null }
            ?: container.uppercase()

    private val MediaStream.resolutionLabel: String?
        get() {
            val width = width ?: return height?.let { "${it}p" }
            return when {
                width >= UHD_MIN_WIDTH -> "4K"
                width >= FULL_HD_MIN_WIDTH -> "1080p"
                width >= HD_MIN_WIDTH -> "720p"
                else -> height?.let { "${it}p" }
            }
        }

    private val MediaStream.rangeLabel: String?
        get() = if (dvProfile != null) "Dolby Vision" else when (hdrFormat) {
            HdrFormat.HDR10 -> "HDR10"
            HdrFormat.HDR10Plus -> "HDR10+"
            HdrFormat.HLG -> "HLG"
            HdrFormat.DolbyVision -> "Dolby Vision"
            null -> null
        }

    private inner class Assessment(val videoPath: VideoPath, val reasons: List<PlanReason>, private val isHdr: Boolean) {
        val isDirectPlayable: Boolean get() = reasons.none { it.blocksDirectPlay }

        val rangeRank: Int
            get() = when (videoPath) {
                VideoPath.DolbyVisionPassthrough, VideoPath.DolbyVisionConverted -> 2
                VideoPath.BaseLayer -> 1
                VideoPath.Plain -> if (isHdr) 1 else 0
            }
    }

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
        val IMAGE_SUBTITLE_CODECS = mapOf("pgssub" to "PGS", "dvdsub" to "VobSub")
        const val UHD_MIN_WIDTH = 3200
        const val FULL_HD_MIN_WIDTH = 1800
        const val HD_MIN_WIDTH = 1200
        val TRANSCODE_QUALITIES = listOf(
            QualityOption("1080p · 20 Mbps", maxBitrate = 20_000_000, maxHeight = 1080),
            QualityOption("1080p · 10 Mbps", maxBitrate = 10_000_000, maxHeight = 1080),
            QualityOption("720p · 4 Mbps", maxBitrate = 4_000_000, maxHeight = 720),
            QualityOption("480p · 1.5 Mbps", maxBitrate = 1_500_000, maxHeight = 480),
        )
    }
}
