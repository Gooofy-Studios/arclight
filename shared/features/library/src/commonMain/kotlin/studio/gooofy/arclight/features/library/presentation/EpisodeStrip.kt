package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem

fun episodeStripStart(episodes: List<MediaItem>, currentId: ItemId?): Int =
    episodes.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
