package studio.gooofy.arclight.android.player

import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.upstream.BandwidthMeter
import studio.gooofy.arclight.core.model.DvProfile
import studio.gooofy.arclight.core.player.PlanReason
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.PlaybackStream
import studio.gooofy.arclight.core.player.VideoPath
import studio.gooofy.arclight.features.playback.presentation.playbackExplanation

data class DiagnosticRow(val label: String, val value: String)

class PlaybackDiagnostics(
    private val plan: PlaybackPlan,
    private val stream: PlaybackStream,
    private val bandwidthMeter: BandwidthMeter,
) : AnalyticsListener {
    private var videoDecoder = ""
    private var audioDecoder = ""
    private var sendsOriginalSound = false

    override fun onVideoDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        videoDecoder = decoderName
    }

    override fun onAudioDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        audioDecoder = decoderName
    }

    override fun onAudioTrackInitialized(eventTime: AnalyticsListener.EventTime, audioTrackConfig: AudioSink.AudioTrackConfig) {
        sendsOriginalSound = !Util.isEncodingLinearPcm(audioTrackConfig.encoding)
    }

    fun rows(player: ExoPlayer): List<DiagnosticRow> {
        val video = player.videoFormat
        val audio = player.audioFormat
        val outputsDolbyVision = isDolbyVisionDecoder(videoDecoder)
        return listOf(
            DiagnosticRow("File", plan.version.name ?: plan.item.title),
            DiagnosticRow("Why", playbackExplanation(plan, stream).text),
            DiagnosticRow("Container", container(player)),
            DiagnosticRow("Video", video?.let(::describeVideo).orEmpty()),
            DiagnosticRow("DV in", dolbyVisionIn(video)),
            DiagnosticRow("DV out", if (outputsDolbyVision) "${video?.codecs} via $videoDecoder" else "none"),
            DiagnosticRow("Path", videoPath()),
            DiagnosticRow("HDR", video?.colorInfo?.let { hdrFormat(it, outputsDolbyVision) }.orEmpty()),
            DiagnosticRow("Audio", audio?.let(::describeAudio) ?: "none"),
            DiagnosticRow("Audio path", audioPath(audio)),
            DiagnosticRow("Network", network()),
            DiagnosticRow("Frames", player.videoDecoderCounters?.let(::describeFrames).orEmpty()),
        ).filter { it.value.isNotEmpty() }
    }

    private fun container(player: ExoPlayer): String {
        val name = if (stream.isTranscoded) "HLS" else plan.version.container
        return "$name, ${"%.1f".format(player.duration.coerceAtLeast(0) / 1000.0)} s"
    }

    private fun dolbyVisionIn(video: Format?): String {
        val profile = plan.version.video?.dvProfile ?: return "none"
        val codecs = video?.codecs?.takeIf { video.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION }
        return listOfNotNull(profile.summary, codecs?.let { "($it)" }).joinToString(" ")
    }

    private fun videoPath(): String {
        val path = if (stream.isTranscoded) "Server HLS (${stream.quality.label})" else directVideoPath()
        return listOf(path, videoDecoder).filter { it.isNotEmpty() }.joinToString(" · ")
    }

    private fun directVideoPath(): String = when (plan.videoPath) {
        VideoPath.DolbyVisionPassthrough -> "DV passthrough"
        VideoPath.DolbyVisionConverted -> "DV converted"
        VideoPath.BaseLayer -> "HDR10 base layer: ${baseLayerReason()}"
        VideoPath.Plain -> "${plan.version.video?.codec.orEmpty().uppercase()} (no DV)"
    }

    private fun baseLayerReason(): String = plan.reasons
        .filterIsInstance<PlanReason.DolbyVisionProfileUnsupported>()
        .firstOrNull()
        ?.let { "no DV decoder for P${it.profile} on this device" }
        ?: "no DV decoder"

    private fun audioPath(audio: Format?): String = when {
        audio == null -> if (plan.audioTracks.isEmpty()) "" else "unsupported, video only"
        sendsOriginalSound -> "Original ${audio.sampleMimeType} → TV or receiver"
        audioDecoder.startsWith("ffmpeg") -> "FFmpeg $audioDecoder → PCM → AudioTrack"
        audioDecoder.isEmpty() -> "${audio.sampleMimeType} → AudioTrack"
        else -> "MediaCodec $audioDecoder → AudioTrack"
    }

    private fun network(): String {
        val fileBitrate = stream.quality.maxBitrate ?: plan.version.bitrate
        val download = "download ${megabits(bandwidthMeter.bitrateEstimate)}"
        return fileBitrate?.let { "$download, file needs ${megabits(it)}" } ?: download
    }
}

private val DvProfile.summary: String
    get() = "P$profile.${"%02d".format(level ?: 0)} compat ${compatibilityId ?: "?"}"

private fun isDolbyVisionDecoder(name: String): Boolean =
    name.isNotEmpty() && MediaCodecUtil.getDecoderInfos(MimeTypes.VIDEO_DOLBY_VISION, false, false).any { it.name == name }

private fun describeVideo(format: Format): String =
    "${format.codecs ?: format.sampleMimeType} ${format.width}x${format.height} @ ${"%.3f".format(format.frameRate)}"

private fun hdrFormat(color: ColorInfo, outputsDolbyVision: Boolean): String {
    val signal = when {
        outputsDolbyVision -> "Dolby Vision"
        color.colorTransfer == C.COLOR_TRANSFER_ST2084 -> "HDR10"
        color.colorTransfer == C.COLOR_TRANSFER_HLG -> "HLG"
        else -> "SDR"
    }
    if (!color.isDataSpaceValid) return signal
    val mastering = if (color.hdrStaticInfo != null) ", static metadata" else ""
    return "$signal (${color.toLogString()}$mastering)"
}

private fun describeAudio(format: Format): String {
    val atmos = if (format.sampleMimeType == MimeTypes.AUDIO_E_AC3_JOC) " JOC (Atmos)" else ""
    return "${format.codecs ?: format.sampleMimeType}$atmos ${format.channelCount}ch ${format.sampleRate} Hz"
}

private fun describeFrames(counters: DecoderCounters): String {
    counters.ensureUpdated()
    return "rendered ${counters.renderedOutputBufferCount}, dropped ${counters.droppedBufferCount}, skipped ${counters.skippedOutputBufferCount}"
}

private fun megabits(bitsPerSecond: Long): String = "%.1f Mbit/s".format(bitsPerSecond / 1e6)
