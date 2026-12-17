package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.StreamDetails
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.features.playback.domain.DolbyVisionChoice
import studio.gooofy.arclight.features.playback.domain.codecLabel
import studio.gooofy.arclight.features.playback.domain.label
import studio.gooofy.arclight.features.playback.domain.rangeLabel
import kotlin.math.pow
import kotlin.math.roundToLong

data class MediaInfo(
    val versionLabel: String,
    val headline: String,
    val reasons: List<String>,
    val file: InfoSection,
    val tabs: List<InfoTab>,
    val dolbyVisionChoice: DolbyVisionChoice?,
)

data class InfoTab(val title: String, val tracks: List<InfoSection>)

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
        file = fileSection(version),
        tabs = listOfNotNull(
            tab("Video", listOfNotNull(version.video), ::videoRows),
            tab("Audio", version.audio) { audioRows(it, capabilities) },
            tab("Subtitles", (version.textSubtitles + version.imageSubtitles).sortedBy { it.index }, ::subtitleRows),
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

private fun tab(title: String, streams: List<MediaStream>, rows: (MediaStream) -> List<InfoRow>): InfoTab? =
    streams.takeIf { it.isNotEmpty() }?.let { InfoTab(title, it.map { stream -> InfoSection(stream.label, rows(stream)) }) }

private fun videoRows(video: MediaStream): List<InfoRow> {
    val details = video.details
    return listOfNotNull(
        InfoRow("Codec", listOfNotNull(video.codecLabel, details.profile).joinToString(" ")),
        details.level?.let { InfoRow("Level", levelLabel(video.codec, it)) },
        if (video.width != null && video.height != null) InfoRow("Resolution", "${video.width} × ${video.height}") else null,
        details.aspectRatio?.let { InfoRow("Aspect ratio", it) },
        details.frameRate?.let { InfoRow("Frame rate", "${frameRateLabel(it)} fps") },
        details.bitrate?.let { InfoRow("Bitrate", bitrateLabel(it)) },
        InfoRow("Range", video.rangeLabel?.let { range -> video.dvProfile?.let { "$range profile ${it.profile}" } ?: range } ?: SDR_LABEL),
        video.bitDepth?.let { InfoRow("Bit depth", "$it-bit") },
        colourLabel(details)?.let { InfoRow("Colour", it) },
        InfoRow("Scan", if (details.isInterlaced) "Interlaced" else "Progressive"),
    )
}

private fun audioRows(audio: MediaStream, capabilities: DeviceCapabilities): List<InfoRow> {
    val details = audio.details
    return listOfNotNull(
        languageRow(audio),
        InfoRow("Codec", if (audio.isAtmos) "${audio.codecLabel} Atmos" else audio.codecLabel),
        channelsLabel(audio)?.let { InfoRow("Channels", it) },
        details.bitrate?.let { InfoRow("Bitrate", "${it / BITS_PER_KILOBIT} kbit/s") },
        details.sampleRate?.let { InfoRow("Sample rate", "${trimmed(it / HERTZ_PER_KILOHERTZ, DECIMALS_SAMPLE_RATE)} kHz") },
        flagsRow(audio),
        InfoRow("On this device", "Can't play").takeIf { audio.codec !in capabilities.audioCodecs },
    )
}

private fun subtitleRows(subtitle: MediaStream): List<InfoRow> = listOfNotNull(
    languageRow(subtitle),
    InfoRow("Format", subtitle.codecLabel),
    InfoRow("Type", if (subtitle.isTextSubtitle) "Text" else "Image"),
    flagsRow(subtitle),
)

private fun languageRow(stream: MediaStream): InfoRow? =
    (stream.details.languageName ?: stream.language?.takeUnless { it == UNDEFINED_LANGUAGE }?.uppercase())?.let { InfoRow("Language", it) }

private fun flagsRow(stream: MediaStream): InfoRow? =
    listOfNotNull(
        "Default".takeIf { stream.isDefault },
        "Forced".takeIf { stream.isForced },
        "SDH".takeIf { stream.details.isHearingImpaired },
        "External".takeIf { stream.isExternal },
    ).takeIf { it.isNotEmpty() }?.let { InfoRow("Marked as", it.joinToString(", ")) }

private fun channelsLabel(audio: MediaStream): String? =
    audio.details.channelLayout?.replaceFirstChar(Char::uppercase) ?: audio.channels?.let { "$it channels" }

private fun levelLabel(codec: String, level: Double): String = when (codec) {
    "hevc", "h265" -> tenths(level / HEVC_LEVEL_SCALE)
    "h264", "avc" -> tenths(level / AVC_LEVEL_SCALE)
    else -> trimmed(level, 0)
}

private fun frameRateLabel(fps: Double): String = trimmed(fps, DECIMALS_FRAME_RATE)

private fun colourLabel(details: StreamDetails): String? =
    listOfNotNull(details.colorPrimaries?.let(::colourName), details.colorTransfer?.let(::colourName))
        .distinct()
        .takeIf { it.isNotEmpty() }
        ?.joinToString(", ")

private fun colourName(value: String): String = COLOUR_NAMES[value.lowercase()] ?: value.uppercase()

private fun trimmed(value: Double, decimals: Int): String {
    val scale = 10.0.pow(decimals)
    val rounded = (value * scale).roundToLong() / scale
    return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
}

private fun sizeLabel(bytes: Long): String =
    if (bytes >= BYTES_PER_GB) "${tenths(bytes.toDouble() / BYTES_PER_GB)} GB" else "${tenths(bytes.toDouble() / BYTES_PER_MB)} MB"

private fun bitrateLabel(bitsPerSecond: Long): String = "${tenths(bitsPerSecond.toDouble() / BITS_PER_MEGABIT)} Mbit/s"

private fun tenths(value: Double): String {
    val tenths = (value * 10).roundToLong()
    return "${tenths / 10}.${tenths % 10}"
}

private const val SDR_LABEL = "SDR"
private const val BYTES_PER_GB = 1_000_000_000L
private const val BYTES_PER_MB = 1_000_000L
private const val BITS_PER_MEGABIT = 1_000_000.0
private const val BITS_PER_KILOBIT = 1_000
private const val UNDEFINED_LANGUAGE = "und"
private const val HERTZ_PER_KILOHERTZ = 1_000.0
private const val HEVC_LEVEL_SCALE = 30.0
private const val AVC_LEVEL_SCALE = 10.0
private const val DECIMALS_FRAME_RATE = 3
private const val DECIMALS_SAMPLE_RATE = 1
private val COLOUR_NAMES = mapOf(
    "bt2020" to "BT.2020",
    "bt709" to "BT.709",
    "smpte170m" to "BT.601",
    "bt470bg" to "BT.601",
    "smpte2084" to "PQ",
    "arib-std-b67" to "HLG",
)
