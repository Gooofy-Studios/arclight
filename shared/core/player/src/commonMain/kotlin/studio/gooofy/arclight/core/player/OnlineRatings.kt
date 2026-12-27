package studio.gooofy.arclight.core.player

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import studio.gooofy.arclight.core.model.MediaItem

data class TitleRatings(val imdb: Double? = null, val critics: Int? = null, val audience: Int? = null, val isLoading: Boolean = false)

interface OnlineRatings {
    fun ratings(item: MediaItem, series: MediaItem?): Flow<TitleRatings>

    object None : OnlineRatings {
        override fun ratings(item: MediaItem, series: MediaItem?): Flow<TitleRatings> = flowOf(TitleRatings())
    }
}
