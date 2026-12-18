package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.HdrFormat
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion

private const val UHD_MIN_WIDTH = 3200
private const val SURROUND_7_1_CHANNELS = 8
private const val SURROUND_5_1_CHANNELS = 6
private const val SDR_LABEL = "SDR"

val MediaItem.qualityBadge: String?
    get() {
        val video = versions.firstOrNull()?.video ?: return null
        val isUhd = (video.width ?: 0) >= UHD_MIN_WIDTH
        val isDolbyVision = video.dvProfile != null || video.hdrFormat == HdrFormat.DolbyVision
        return listOfNotNull("4K".takeIf { isUhd }, "DV".takeIf { isDolbyVision }).joinToString(" ").ifEmpty { null }
    }

val MediaItem.badges: List<String>
    get() {
        val version = versions.firstOrNull() ?: return emptyList()
        return version.badges(version.audio.firstOrNull { it.isDefault } ?: version.audio.firstOrNull())
    }

internal fun MediaVersion.badges(audio: MediaStream?): List<String> = listOfNotNull(
    "4K".takeIf { (video?.width ?: 0) >= UHD_MIN_WIDTH },
    video?.let { if (it.dvProfile != null) "Dolby Vision" else it.hdrFormat?.label ?: SDR_LABEL },
    "Atmos".takeIf { audio?.isAtmos == true },
    audio?.channels?.let(::channelLabel),
)

private val HdrFormat.label: String
    get() = when (this) {
        HdrFormat.HDR10 -> "HDR10"
        HdrFormat.HDR10Plus -> "HDR10+"
        HdrFormat.HLG -> "HLG"
        HdrFormat.DolbyVision -> "Dolby Vision"
    }

private fun channelLabel(channels: Int): String? = when {
    channels >= SURROUND_7_1_CHANNELS -> "7.1"
    channels >= SURROUND_5_1_CHANNELS -> "5.1"
    else -> null
}
