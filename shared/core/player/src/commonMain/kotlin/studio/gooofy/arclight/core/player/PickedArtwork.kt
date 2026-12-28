package studio.gooofy.arclight.core.player

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SourceId

interface PickedArtwork {
    val chosenServer: SourceId?
    val serverChanges: Flow<Unit>

    suspend fun applyTo(items: List<MediaItem>, unreachable: Set<SourceId> = emptySet()): List<MediaItem>

    suspend fun remember(kind: ArtworkKind, saved: List<MediaItem>, others: List<MediaItem>)

    object None : PickedArtwork {
        override val chosenServer: SourceId? = null
        override val serverChanges: Flow<Unit> = emptyFlow()

        override suspend fun applyTo(items: List<MediaItem>, unreachable: Set<SourceId>): List<MediaItem> = items

        override suspend fun remember(kind: ArtworkKind, saved: List<MediaItem>, others: List<MediaItem>) = Unit
    }
}
