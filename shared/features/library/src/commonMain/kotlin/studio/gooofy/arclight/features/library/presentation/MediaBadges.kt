package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.HdrFormat
import studio.gooofy.arclight.core.model.MediaItem

private const val UHD_MIN_WIDTH = 3200

val MediaItem.qualityBadge: String?
    get() {
        val video = versions.firstOrNull()?.video ?: return null
        val isUhd = (video.width ?: 0) >= UHD_MIN_WIDTH
        val isDolbyVision = video.dvProfile != null || video.hdrFormat == HdrFormat.DolbyVision
        return listOfNotNull("4K".takeIf { isUhd }, "DV".takeIf { isDolbyVision }).joinToString(" ").ifEmpty { null }
    }
