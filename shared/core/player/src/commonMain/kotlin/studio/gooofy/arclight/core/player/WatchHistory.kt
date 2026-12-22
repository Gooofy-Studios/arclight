package studio.gooofy.arclight.core.player

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import studio.gooofy.arclight.core.model.MediaItem

interface WatchHistory {
    val imports: Flow<Unit>

    fun finished(item: MediaItem)

    fun marked(items: List<MediaItem>, played: Boolean)

    object None : WatchHistory {
        override val imports: Flow<Unit> = emptyFlow()

        override fun finished(item: MediaItem) = Unit

        override fun marked(items: List<MediaItem>, played: Boolean) = Unit
    }
}
