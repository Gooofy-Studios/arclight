package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.model.allCopies
import studio.gooofy.arclight.core.model.SubtitleFormat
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

class PlaybackPlanner(private val sourceNames: SourceNames = SourceNames { null }) {
    fun plan(
        item: MediaItem,
        version: MediaVersion,
        subtitleEndpoints: Map<Int, StreamEndpoint>,
        capabilities: DeviceCapabilities,
        audioLanguage: AudioLanguage? = null,
        prefersHdr10: Boolean = false,
        subtitles: SubtitleRules = SubtitleRules(),
    ): PlaybackPlan {
        val assessment = assess(version, capabilities, prefersHdr10)
        val audioTracks = audioTracks(version, capabilities)
        val subtitleTracks = subtitleTracks(version, subtitleEndpoints)
        val audioStreamIndex = preferredAudioIndex(version, audioTracks, audioLanguage)
        return PlaybackPlan(
            item = item,
            version = version,
            versions = versionOptions(item, capabilities),
            method = if (assessment.isDirectPlayable) PlaybackMethod.DirectPlay else PlaybackMethod.Transcode,
            videoPath = assessment.videoPath,
            startSeconds = item.userData.positionSeconds,
            qualities = qualities(version, assessment, capabilities),
            audioTracks = audioTracks,
            audioStreamIndex = audioStreamIndex,
            subtitleTracks = subtitleTracks,
            subtitleStreamIndex = subtitles.streamIndex(version, audioStreamIndex),
            reasons = assessment.reasons,
        )
    }

    fun choices(
        item: MediaItem,
        capabilities: DeviceCapabilities,
        audioLanguage: AudioLanguage?,
        pick: VersionPick = VersionPick.Default,
        subtitles: SubtitleRules = SubtitleRules(),
    ): TrackChoices? {
        val options = versionOptions(item, capabilities)
        val chosen = pick.key?.let { key -> options.firstOrNull(key::matches) }
        val selected = chosen ?: defaultOption(item, options, capabilities, pick.prefersBestCopy) ?: return null
        val version = versionOf(item, selected) ?: return null
        val audioTracks = audioTracks(version, capabilities)
        val audioStreamIndex = preferredAudioIndex(version, audioTracks, audioLanguage)
        return TrackChoices(
            versions = options,
            audioTracks = audioTracks,
            subtitles = version.playableSubtitles.map { SubtitleOption(it.index, it.label) },
            selection = TrackSelection(version.id, audioStreamIndex, subtitles.streamIndex(version, audioStreamIndex), selected.sourceId),
            isChosen = chosen != null,
            isRemembered = chosen != null && pick.isRemembered,
        )
    }

    private fun defaultOption(item: MediaItem, options: List<VersionOption>, capabilities: DeviceCapabilities, prefersBestCopy: Boolean): VersionOption? {
        if (prefersBestCopy) return options.firstOrNull()
        val best = bestVersion(item, capabilities) ?: return null
        return options.firstOrNull { it.id == best.id && it.isOn(item) }
    }

    private fun versionOf(item: MediaItem, option: VersionOption): MediaVersion? =
        item.allCopies.firstOrNull { option.isOn(it) }?.versions?.firstOrNull { it.id == option.id }

    fun bestVersion(item: MediaItem, capabilities: DeviceCapabilities): MediaVersion? = item.versions
        .map { it to assess(it, capabilities) }
        .filter { (_, assessment) -> assessment.isDirectPlayable }
        .maxWithOrNull(byQuality)
        ?.first
        ?: item.versions.firstOrNull()

    fun bestCopy(copies: List<MediaItem>, capabilities: DeviceCapabilities, isAtHome: (MediaItem) -> Boolean): MediaItem? = copies
        .mapNotNull { copy -> bestVersion(copy, capabilities)?.let { version -> CopyChoice(copy, version, assess(version, capabilities)) } }
        .maxWithOrNull(byPlayability.thenBy { isAtHome(it.copy) })
        ?.copy

    private val byPlayability: Comparator<CopyChoice>
        get() = compareBy<CopyChoice> { it.assessment.isDirectPlayable }.thenBy(byQuality) { it.version to it.assessment }

    private val byQuality: Comparator<Pair<MediaVersion, Assessment>> =
        compareBy({ (version, _) -> version.video?.width ?: 0 }, { it.second.rangeRank }, { (version, _) -> version.bitrate ?: 0 })

    private inner class CopyChoice(val copy: MediaItem, val version: MediaVersion, val assessment: Assessment)

    fun convertsDolbyVision(version: MediaVersion, capabilities: DeviceCapabilities): Boolean =
        assess(version, capabilities).videoPath == VideoPath.DolbyVisionConverted && version.video?.hasHdrBaseLayer == true

    private fun assess(version: MediaVersion, capabilities: DeviceCapabilities, prefersHdr10: Boolean = false): Assessment {
        val reasons = mutableListOf<PlanReason>()
        val videoPath = version.video?.let { videoPath(it, capabilities, prefersHdr10, reasons) } ?: VideoPath.Plain
        version.video?.let { checkVideoDecoder(it, capabilities, reasons) }
        checkContainer(version, capabilities, reasons)
        checkAudio(version, capabilities, reasons)
        return Assessment(videoPath, reasons, isHdr = version.video?.hdrFormat != null)
    }

    private fun videoPath(
        video: MediaStream,
        capabilities: DeviceCapabilities,
        prefersHdr10: Boolean,
        reasons: MutableList<PlanReason>,
    ): VideoPath {
        if (video.codec !in capabilities.videoCodecs) reasons += PlanReason.VideoCodecUnsupported(video.codec)
        val profile = video.dvProfile?.profile ?: return VideoPath.Plain
        val converts = profile == 7 && capabilities.convertsProfileSeven
        return when {
            profile in capabilities.dolbyVisionProfiles -> VideoPath.DolbyVisionPassthrough
            converts && prefersHdr10 && video.hasHdrBaseLayer -> VideoPath.BaseLayer.also {
                reasons += PlanReason.Hdr10Preferred(profile)
            }
            converts -> VideoPath.DolbyVisionConverted.also {
                reasons += PlanReason.DolbyVisionConverted(profile)
            }
            video.hasHdrBaseLayer -> VideoPath.BaseLayer.also {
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

    private fun qualities(version: MediaVersion, assessment: Assessment, capabilities: DeviceCapabilities): List<QualityOption> = when {
        assessment.isDirectPlayable -> listOf(QualityOption.Original) + dataSavingQualities(version)
        assessment.isRemuxable(version, capabilities) -> listOf(QualityOption.OriginalVideo) + dataSavingQualities(version)
        else -> replacementQualities(version)
    }

    private fun dataSavingQualities(version: MediaVersion): List<QualityOption> {
        val sourceBitrate = version.bitrate ?: Long.MAX_VALUE
        return TRANSCODE_QUALITIES.filter { it.maxBitrate!! < sourceBitrate }.ifEmpty { listOf(TRANSCODE_QUALITIES.last()) }
    }

    private fun replacementQualities(version: MediaVersion): List<QualityOption> {
        val sourceHeight = version.video.frameHeight.coerceIn(MIN_REPLACEMENT_HEIGHT, MAX_REPLACEMENT_HEIGHT)
        val lowestAtSourceHeight = TRANSCODE_QUALITIES.last { it.maxHeight!! >= sourceHeight }
        val heightLimit = maxOf(lowestAtSourceHeight.maxHeight!!, HD_HEIGHT)
        val bitrateLimit = version.h264Bitrate
        return TRANSCODE_QUALITIES.filter {
            it.maxHeight!! <= heightLimit && (it.maxBitrate!! < bitrateLimit || it.maxBitrate!! <= lowestAtSourceHeight.maxBitrate!!)
        }
    }

    private val MediaStream?.frameHeight: Int
        get() = listOfNotNull(this?.height, this?.width?.let { it * 9 / 16 }).maxOrNull() ?: MAX_REPLACEMENT_HEIGHT

    private val MediaVersion.h264Bitrate: Long
        get() = bitrate?.let { if (video?.codec in EFFICIENT_CODECS) it * H264_BITRATE_FACTOR else it } ?: Long.MAX_VALUE

    private fun audioTracks(version: MediaVersion, capabilities: DeviceCapabilities): List<AudioTrack> =
        version.audio.map {
            AudioTrack(it.index, it.label, isPlayable = it.codec in capabilities.audioCodecs, isPassedThrough = it.codec in capabilities.passthroughAudioCodecs)
        }

    private fun preferredAudioIndex(version: MediaVersion, tracks: List<AudioTrack>, language: AudioLanguage?): Int? {
        val playable = tracks.filter { it.isPlayable }.map { it.streamIndex }.toSet()
        val passedThrough = tracks.filter { it.isPassedThrough }.map { it.streamIndex }.toSet()
        val candidates = version.audio.filter { it.index in playable }
        val inLanguage = candidates.filter { language?.matches(it.language) == true }
        val best = inLanguage.maxWithOrNull(compareBy({ it.isAtmos && it.index in passedThrough }, { it.isAtmos }, { it.channels ?: 0 }, { it.isDefault }))
        return (best ?: candidates.firstOrNull { it.isDefault } ?: candidates.firstOrNull())?.index
    }

    private fun versionOptions(item: MediaItem, capabilities: DeviceCapabilities): List<VersionOption> {
        val ranked = item.allCopies
            .flatMap { copy -> copy.versions.map { CopyChoice(copy, it, assess(it, capabilities)) } }
            .sortedWith(byPlayability.reversed())
        return ranked.mapIndexed { index, choice ->
            VersionOption(
                id = choice.version.id,
                label = choice.version.optionLabel,
                sourceId = choice.copy.sourceId,
                itemId = choice.copy.id,
                detail = listOfNotNull(choice.version.bitrateLabel, sourceNames.nameOf(choice.copy.sourceId)?.let { "on $it" }).joinToString(", "),
                isBest = index == 0 && ranked.size > 1,
            )
        }
    }

    private fun subtitleTracks(version: MediaVersion, endpoints: Map<Int, StreamEndpoint>): List<SubtitleTrack> =
        version.playableSubtitles.mapNotNull { stream ->
            val delivery = if (stream.isTextSubtitle) {
                endpoints[stream.index]?.let { SubtitleDelivery.Text(SubtitleFormat.forCodec(stream.codec), it) }
            } else {
                SubtitleDelivery.Image
            }
            delivery?.let { SubtitleTrack(stream.index, stream.label, stream.isForced, stream.isExternal, it) }
        }

    private val MediaStream.hasHdrBaseLayer: Boolean
        get() = dvProfile?.compatibilityId in HDR_BASE_LAYERS

    private inner class Assessment(val videoPath: VideoPath, val reasons: List<PlanReason>, private val isHdr: Boolean) {
        val isDirectPlayable: Boolean get() = reasons.none { it.blocksDirectPlay }

        fun isRemuxable(version: MediaVersion, capabilities: DeviceCapabilities): Boolean =
            version.video?.codec in capabilities.streamCopyVideoCodecs && reasons.filter { it.blocksDirectPlay }.all { it.isSolvedByRemux }

        val rangeRank: Int
            get() = when (videoPath) {
                VideoPath.DolbyVisionPassthrough, VideoPath.DolbyVisionConverted -> 2
                VideoPath.BaseLayer -> 1
                VideoPath.Plain -> if (isHdr) 1 else 0
            }
    }

    private companion object {
        val HDR_BASE_LAYERS = setOf(1, 2, 4, 6)
        val EFFICIENT_CODECS = setOf("hevc", "av1", "vp9")
        const val H264_BITRATE_FACTOR = 2
        const val MIN_REPLACEMENT_HEIGHT = 480
        const val HD_HEIGHT = 720
        const val MAX_REPLACEMENT_HEIGHT = 1080
        val TRANSCODE_QUALITIES = listOf(
            QualityOption("1080p · 20 Mbps", maxBitrate = 20_000_000, maxHeight = 1080),
            QualityOption("1080p · 12 Mbps", maxBitrate = 12_000_000, maxHeight = 1080),
            QualityOption("1080p · 10 Mbps", maxBitrate = 10_000_000, maxHeight = 1080),
            QualityOption("1080p · 8 Mbps", maxBitrate = 8_000_000, maxHeight = 1080),
            QualityOption("1080p · 6 Mbps", maxBitrate = 6_000_000, maxHeight = 1080),
            QualityOption("720p · 4 Mbps", maxBitrate = 4_000_000, maxHeight = 720),
            QualityOption("720p · 3 Mbps", maxBitrate = 3_000_000, maxHeight = 720),
            QualityOption("480p · 1.5 Mbps", maxBitrate = 1_500_000, maxHeight = 480),
            QualityOption("360p · 0.4 Mbps", maxBitrate = 400_000, maxHeight = 360),
        )
    }
}

internal val PlanReason.blocksDirectPlay: Boolean
    get() = when (this) {
        is PlanReason.DolbyVisionConverted, is PlanReason.Hdr10Preferred -> false
        is PlanReason.DolbyVisionProfileUnsupported -> profileHasNoFallback
        else -> true
    }

private val PlanReason.isSolvedByRemux: Boolean
    get() = this is PlanReason.ContainerUnsupported || this is PlanReason.AudioCodecUnsupported

private val PlanReason.DolbyVisionProfileUnsupported.profileHasNoFallback: Boolean
    get() = profile == 5
