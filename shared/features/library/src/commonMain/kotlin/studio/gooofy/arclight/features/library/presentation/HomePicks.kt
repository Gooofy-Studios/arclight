package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType

private const val PICK_BADGES = 2

data class HomePick(val item: MediaItem, val playTarget: MediaItem?)

val HomePick.tag: String get() = if (item.type == MediaItemType.Series) "Unwatched series" else "From your library"

val HomePick.facts: String get() = (item.detailFacts + item.badges.take(PICK_BADGES)).joinToString(" · ")

fun pickPosition(index: Int, count: Int): String = "${twoDigits(index + 1)} / ${twoDigits(count)}"

private fun twoDigits(value: Int): String = value.toString().padStart(2, '0')
