package studio.gooofy.arclight.sources.jellyfin

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.gooofy.arclight.core.model.MarkerKind
import studio.gooofy.arclight.core.model.MediaMarker
import studio.gooofy.arclight.core.model.SheetLayout

@Serializable
internal data class SegmentsDto(@SerialName("Items") val items: List<SegmentDto> = emptyList())

@Serializable
internal data class SegmentDto(
    @SerialName("Type") val type: String,
    @SerialName("StartTicks") val startTicks: Long,
    @SerialName("EndTicks") val endTicks: Long,
) {
    fun toMarker(): MediaMarker? = when (type) {
        "Intro" -> MediaMarker(MarkerKind.Intro, startTicks / TICKS_PER_SECOND, endTicks / TICKS_PER_SECOND)
        "Outro" -> MediaMarker(MarkerKind.Credits, startTicks / TICKS_PER_SECOND, endSeconds = null)
        else -> null
    }
}

@Serializable
internal data class TrickplayItemDto(@SerialName("Trickplay") val trickplay: Map<String, Map<String, TrickplayInfoDto>> = emptyMap())

@Serializable
internal data class TrickplayInfoDto(
    @SerialName("Width") val width: Int,
    @SerialName("Height") val height: Int,
    @SerialName("TileWidth") val tileWidth: Int,
    @SerialName("TileHeight") val tileHeight: Int,
    @SerialName("ThumbnailCount") val thumbnailCount: Int,
    @SerialName("Interval") val interval: Int,
) {
    fun toLayout() = SheetLayout(tileWidth, tileHeight, width, height, thumbnailCount, interval / MILLIS_PER_SECOND)
}

private const val TICKS_PER_SECOND = 10_000_000.0
private const val MILLIS_PER_SECOND = 1_000.0
