package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlanReason
import studio.gooofy.arclight.core.player.PlaybackMethod
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.VideoPath
import studio.gooofy.arclight.features.playback.domain.DolbyVisionChoice
import studio.gooofy.arclight.features.playback.domain.label
import studio.gooofy.arclight.features.playback.domain.rangeLabel
import kotlin.math.roundToLong

data class MediaInfo(
    val versionLabel: String,
    val headline: String,
    val reasons: List<String>,
    val sections: List<InfoSection>,
    val dolbyVisionChoice: DolbyVisionChoice?,
)

data class InfoSection(val title: String, val rows: List<InfoRow>)

data class InfoRow(val label: String, val value: String? = null)

val DolbyVisionChoice.label: String
    get() = when (this) {
        DolbyVisionChoice.Default -> "Default"
        DolbyVisionChoice.DolbyVision -> "Dolby Vision"
        DolbyVisionChoice.Hdr10 -> "HDR10"
    }

internal fun mediaInfo(plan: PlaybackPlan, capabilities: DeviceCapabilities, dolbyVisionChoice: DolbyVisionChoice?): MediaInfo {
    val version = plan.version
    return MediaInfo(
        versionLabel = version.label,
        headline = plan.headline,
        reasons = plan.reasons.map { it.label },
        sections = listOfNotNull(
            fileSection(version),
            version.video?.let(::videoSection),
            audioSection(version, capabilities),
            subtitleSection(version),
        ),
        dolbyVisionChoice = dolbyVisionChoice,
    )
}

private val PlaybackPlan.headline: String
    get() = when {
        method == PlaybackMethod.Transcode -> "Converted by the server"
        else -> when (videoPath) {
            VideoPath.DolbyVisionPassthrough -> "Plays directly in Dolby Vision"
            VideoPath.DolbyVisionConverted -> "Plays directly in Dolby Vision, converted on this device"
            VideoPath.BaseLayer -> "Plays directly in HDR10"
            VideoPath.Plain -> "Plays directly"
        }
    }

private val PlanReason.label: String
    get() = when (this) {
        is PlanReason.ContainerUnsupported -> "This device can't open ${container.uppercase()} files."
        is PlanReason.VideoCodecUnsupported -> "This device can't decode ${codec.uppercase()} video."
        is PlanReason.VideoExceedsDecoder -> "The video is too large for this device's ${codec.uppercase()} decoder."
        is PlanReason.AudioCodecUnsupported -> "This device can't play ${codec.uppercase()} audio."
        is PlanReason.DolbyVisionProfileUnsupported -> "This device doesn't support Dolby Vision profile $profile."
        is PlanReason.DolbyVisionConverted -> "Dolby Vision profile $fromProfile is converted to profile 8.1 while it plays."
        is PlanReason.Hdr10Preferred -> "HDR10 is chosen over converting Dolby Vision profile $fromProfile."
    }

private fun fileSection(version: MediaVersion) = InfoSection(
    "File",
    listOfNotNull(
        InfoRow("Container", version.container.uppercase()),
        version.sizeBytes?.let { InfoRow("Size", sizeLabel(it)) },
        version.bitrate?.let { InfoRow("Bitrate", bitrateLabel(it)) },
    ),
)

private fun videoSection(video: MediaStream) = InfoSection(
    "Video",
    listOfNotNull(
        InfoRow("Codec", video.codec.uppercase()),
        if (video.width != null && video.height != null) InfoRow("Resolution", "${video.width} × ${video.height}") else null,
        video.bitDepth?.let { InfoRow("Bit depth", "$it-bit") },
        video.rangeLabel?.let { InfoRow("Range", video.dvProfile?.let { dv -> "$it profile ${dv.profile}" } ?: it) },
    ),
)

private fun audioSection(version: MediaVersion, capabilities: DeviceCapabilities): InfoSection? =
    streamSection("Audio", version.audio) { it.takeIf { it.codec !in capabilities.audioCodecs }?.let { "Not supported" } }

private fun subtitleSection(version: MediaVersion): InfoSection? =
    streamSection("Subtitles", (version.textSubtitles + version.imageSubtitles).sortedBy { it.index }) { null }

private fun streamSection(title: String, streams: List<MediaStream>, value: (MediaStream) -> String?): InfoSection? =
    streams.takeIf { it.isNotEmpty() }?.let { InfoSection(title, it.map { stream -> InfoRow(stream.label, value(stream)) }) }

private fun sizeLabel(bytes: Long): String =
    if (bytes >= BYTES_PER_GB) "${tenths(bytes.toDouble() / BYTES_PER_GB)} GB" else "${tenths(bytes.toDouble() / BYTES_PER_MB)} MB"

private fun bitrateLabel(bitsPerSecond: Long): String = "${tenths(bitsPerSecond.toDouble() / BITS_PER_MEGABIT)} Mbit/s"

private fun tenths(value: Double): String {
    val tenths = (value * 10).roundToLong()
    return "${tenths / 10}.${tenths % 10}"
}

private const val BYTES_PER_GB = 1_000_000_000L
private const val BYTES_PER_MB = 1_000_000L
private const val BITS_PER_MEGABIT = 1_000_000.0
