package studio.gooofy.arclight.features.library.domain

import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.allCopies
import studio.gooofy.arclight.core.model.withCopies

internal fun titleKeys(item: MediaItem, seriesProviderIds: Map<String, String>): Set<String> = when (item.type) {
    MediaItemType.Movie, MediaItemType.Series -> providerKeys(item.type, item.providerIds)
    MediaItemType.Episode -> episodeKeys(item, seriesProviderIds)
    else -> emptySet()
}

internal fun showKeys(seriesProviderIds: Map<String, String>): Set<String> = providerKeys(MediaItemType.Series, seriesProviderIds)

internal fun matchedProviderIds(providerIds: Map<String, String>): Map<String, String> =
    providerIds.filterKeys { it in MATCHED_PROVIDERS }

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

private fun episodeKeys(episode: MediaItem, seriesProviderIds: Map<String, String>): Set<String> {
    val season = episode.seasonNumber ?: return emptySet()
    val number = episode.episodeNumber ?: return emptySet()
    return showKeys(seriesProviderIds).mapTo(mutableSetOf()) { "$it/s${season}e$number" }
}

private fun providerKeys(type: MediaItemType, providerIds: Map<String, String>): Set<String> =
    matchedProviderIds(providerIds).mapTo(mutableSetOf()) { (name, id) -> "${type.name}/$name/${id.lowercase()}" }

private val MATCHED_PROVIDERS = setOf("imdb", "tmdb", "tvdb")
