package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId

enum class DolbyVisionChoice { Default, DolbyVision, Hdr10 }

fun PlaybackPreferences.prefersHdr10(sourceId: SourceId, itemId: ItemId): Boolean = when (dolbyVisionChoice(sourceId, itemId)) {
    DolbyVisionChoice.Default -> prefersHdr10.value
    DolbyVisionChoice.DolbyVision -> false
    DolbyVisionChoice.Hdr10 -> true
}
