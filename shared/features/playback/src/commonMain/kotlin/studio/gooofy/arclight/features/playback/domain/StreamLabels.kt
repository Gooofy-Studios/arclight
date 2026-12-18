package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.HdrFormat
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion

internal val MediaStream.label: String
    get() = title ?: listOfNotNull(language, codecLabel).joinToString(" ")

internal val MediaStream.codecLabel: String
    get() = IMAGE_SUBTITLE_CODECS[codec.lowercase()] ?: codec.uppercase()

internal val MediaVersion.label: String
    get() = name?.takeIf { it.isNotBlank() }
        ?: video?.let { listOfNotNull(it.resolutionLabel, it.rangeLabel).joinToString(" ") }?.ifEmpty { null }
        ?: container.uppercase()

internal val MediaVersion.optionLabel: String
    get() = if (name.isNullOrBlank()) listOfNotNull(label, audioLabel).joinToString(", ") else label

internal val MediaVersion.bitrateLabel: String?
    get() = bitrate?.let { "${maxOf(1, (it + HALF_MEGABIT) / MEGABIT)} Mb/s" }

private val MediaVersion.audioLabel: String?
    get() {
        val best = audio.maxWithOrNull(compareBy({ it.isAtmos }, { it.channels ?: 0 })) ?: return null
        return if (best.isAtmos) "Atmos" else CHANNEL_LAYOUTS[best.channels]
    }

internal val MediaStream.resolutionLabel: String?
    get() {
        val width = width ?: return height?.let { "${it}p" }
        return when {
            width >= UHD_MIN_WIDTH -> "4K"
            width >= FULL_HD_MIN_WIDTH -> "1080p"
            width >= HD_MIN_WIDTH -> "720p"
            else -> height?.let { "${it}p" }
        }
    }

internal val MediaStream.rangeLabel: String?
    get() = if (dvProfile != null) "Dolby Vision" else when (hdrFormat) {
        HdrFormat.HDR10 -> "HDR10"
        HdrFormat.HDR10Plus -> "HDR10+"
        HdrFormat.HLG -> "HLG"
        HdrFormat.DolbyVision -> "Dolby Vision"
        null -> null
    }

private val CHANNEL_LAYOUTS = mapOf(1 to "Mono", 2 to "Stereo", 6 to "5.1", 8 to "7.1")
private const val MEGABIT = 1_000_000L
private const val HALF_MEGABIT = 500_000L
private val IMAGE_SUBTITLE_CODECS = mapOf("pgssub" to "PGS", "dvdsub" to "VobSub")
private const val UHD_MIN_WIDTH = 3200
private const val FULL_HD_MIN_WIDTH = 1800
private const val HD_MIN_WIDTH = 1200
