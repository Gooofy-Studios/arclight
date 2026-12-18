package studio.gooofy.arclight.core.player

import studio.gooofy.arclight.core.model.MediaItem

interface TitleCopyFinder {
    val picksBestVersion: Boolean

    suspend fun copiesOf(item: MediaItem): List<MediaItem>

    object None : TitleCopyFinder {
        override val picksBestVersion = false

        override suspend fun copiesOf(item: MediaItem): List<MediaItem> = emptyList()
    }
}
