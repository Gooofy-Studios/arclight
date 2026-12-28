package studio.gooofy.arclight.core.player

import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SourceId

interface PickedArtwork {
    fun applyTo(items: List<MediaItem>, unreachable: Set<SourceId> = emptySet()): List<MediaItem>

    suspend fun remember(kind: ArtworkKind, saved: List<MediaItem>, others: List<MediaItem>)

    object None : PickedArtwork {
        override fun applyTo(items: List<MediaItem>, unreachable: Set<SourceId>): List<MediaItem> = items

        override suspend fun remember(kind: ArtworkKind, saved: List<MediaItem>, others: List<MediaItem>) = Unit
    }
}
