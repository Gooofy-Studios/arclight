package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlaybackPlan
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
    val explanation = playbackExplanation(plan)
    return MediaInfo(
        versionLabel = version.label,
        headline = explanation.headline,
        reasons = explanation.reasons,
        sections = listOfNotNull(
            fileSection(version),
            version.video?.let(::videoSection),
            audioSection(version, capabilities),
            subtitleSection(version),
        ),
        dolbyVisionChoice = dolbyVisionChoice,
    )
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
