package studio.gooofy.arclight.features.library.domain

import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.allCopies
import studio.gooofy.arclight.core.model.withCopies

internal fun mergeCopies(items: List<MediaItem>, keysOf: (MediaItem) -> Set<String>): List<MediaItem> {
    val groups = mutableListOf<MutableList<MediaItem>>()
    val groupByKey = mutableMapOf<String, Int>()
    items.flatMap { it.allCopies }.distinctBy { it.sourceId to it.id }.forEach { item ->
        val keys = keysOf(item)
        val index = keys.mapNotNull(groupByKey::get).distinct()
            .firstOrNull { index -> groups[index].none { it.sourceId == item.sourceId } }
            ?: groups.size.also { groups += mutableListOf<MediaItem>() }
        groups[index] += item
        keys.forEach { groupByKey.getOrPut(it) { index } }
    }
    return groups.map { it.first().withCopies(it.drop(1)) }
}
