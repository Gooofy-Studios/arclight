package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import kotlin.math.roundToInt

fun episodeStripStart(episodes: List<MediaItem>, currentId: ItemId?): Int =
    episodes.indexOfFirst { it.id == currentId }.coerceAtLeast(0)

fun episodeStripPageCount(episodeCount: Int, perPage: Int): Int = (episodeCount + perPage - 1) / perPage

fun episodeStripPage(leadingIndex: Int, episodeCount: Int, perPage: Int): Int {
    val lastPage = maxOf(episodeStripPageCount(episodeCount, perPage) - 1, 0)
    val progress = leadingIndex.toFloat() / maxOf(episodeCount - perPage, 1)
    return (progress * lastPage).roundToInt().coerceIn(0, lastPage)
}
