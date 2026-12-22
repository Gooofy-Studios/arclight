package studio.gooofy.arclight.features.library.domain

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.providerKeys
import studio.gooofy.arclight.core.player.ListedTitle
import studio.gooofy.arclight.core.player.TitleLists
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

data class ListMatch(val matched: Int, val total: Int)

class ListedTitles(
    private val repository: LibraryRepository,
    private val lists: TitleLists,
    private val titles: UnifiedTitles,
) {
    private val indexes = mutableMapOf<SourceId, TitleIndex>()

    suspend fun match(listId: String): ListMatch? = try {
        val listed = lists.titles(listId)
        ListMatch(copiesOf(listed, allSources).size, listed.size)
    } catch (_: AppException) {
        null
    }

    suspend fun items(listId: String, sources: List<SourceId> = allSources, limit: Int = Int.MAX_VALUE): List<MediaItem> {
        val copies = copiesOf(lists.titles(listId), sources).take(limit).flatten()
        val loaded = coroutineScope {
            copies.groupBy({ it.sourceId }, { it.id }).map { (source, ids) -> async { itemsOrEmpty(source, ids) } }.awaitAll()
        }.flatten().associateBy { it.sourceId to it.id }
        return titles.merge(copies.mapNotNull { loaded[it.sourceId to it.id] })
    }

    private val allSources: List<SourceId> get() = repository.sessions.value.map { it.sourceId }

    private suspend fun copiesOf(listed: List<ListedTitle>, sources: List<SourceId>): List<List<MediaItem>> {
        if (listed.isEmpty()) return emptyList()
        val indexes = coroutineScope { sources.map { async { index(it) } }.awaitAll() }
        return listed.map { title ->
            val keys = providerKeys(title.type, title.providerIds)
            indexes.mapNotNull { index -> keys.firstNotNullOfOrNull(index::get) }
        }.filter { it.isNotEmpty() }
    }

    private suspend fun index(sourceId: SourceId): Map<String, MediaItem> {
        indexes[sourceId]?.takeIf { it.expires.hasNotPassedNow() }?.let { return it.byKey }
        return try {
            val byKey = repository.titles(sourceId).flatMap { item -> providerKeys(item.type, item.providerIds).map { it to item } }.toMap()
            byKey.also { indexes[sourceId] = TitleIndex(it, TimeSource.Monotonic.markNow() + INDEX_LIFETIME) }
        } catch (_: AppException) {
            emptyMap()
        }
    }

    private suspend fun itemsOrEmpty(sourceId: SourceId, ids: List<ItemId>): List<MediaItem> = try {
        repository.itemsWithIds(sourceId, ids)
    } catch (_: AppException) {
        emptyList()
    }

    private class TitleIndex(val byKey: Map<String, MediaItem>, val expires: TimeMark)

    private companion object {
        val INDEX_LIFETIME = 10.minutes
    }
}
