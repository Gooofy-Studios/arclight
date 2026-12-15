package studio.gooofy.arclight.features.library.domain

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import studio.gooofy.arclight.core.model.ItemPage
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SortField

internal class MergedPager(
    sources: List<BrowseSource>,
    private val order: Comparator<MediaItem> = ItemSort().order,
    private val fetch: suspend (BrowseSource, startIndex: Int) -> ItemPage,
) {
    private val cursors = sources.map(::Cursor)

    val totalCount: Int? get() = cursors.map { it.totalCount ?: return null }.sum()

    suspend fun next(): List<MediaItem> {
        coroutineScope { cursors.filter { it.needsPage }.map { async { it.load(fetch) } }.awaitAll() }
        return cursors.singleOrNull()?.drainAll() ?: drainInOrder()
    }

    private fun drainInOrder(): List<MediaItem> = buildList {
        while (true) {
            val open = cursors.filterNot { it.isFinished }
            if (open.isEmpty() || open.any { it.buffer.isEmpty() }) break
            add(open.minWith { a, b -> order.compare(a.buffer.first(), b.buffer.first()) }.buffer.removeFirst())
        }
    }

    private class Cursor(val source: BrowseSource) {
        val buffer = ArrayDeque<MediaItem>()
        var totalCount: Int? = null
        private var fetched = 0

        private val isExhausted: Boolean get() = totalCount?.let { fetched >= it } ?: false
        val isFinished: Boolean get() = isExhausted && buffer.isEmpty()
        val needsPage: Boolean get() = buffer.isEmpty() && !isExhausted

        suspend fun load(fetch: suspend (BrowseSource, Int) -> ItemPage) {
            val page = fetch(source, fetched)
            fetched += page.items.size
            totalCount = if (page.items.isEmpty()) fetched else page.totalCount
            buffer.addAll(page.items)
        }

        fun drainAll(): List<MediaItem> = buffer.toList().also { buffer.clear() }
    }
}

internal val ItemSort.order: Comparator<MediaItem>
    get() {
        val byName = compareBy<MediaItem> { it.sortName.lowercase() }
        val byField: Comparator<MediaItem> = when (field) {
            SortField.Name -> byName
            SortField.DateAdded -> compareBy { it.addedAt }
            SortField.ReleaseDate -> compareBy<MediaItem> { it.year }.thenBy { it.details.premiered?.month }
            SortField.Rating -> compareBy { it.details.communityRating }
            SortField.Runtime -> compareBy { it.runtimeSeconds }
        }
        return (if (descending) byField.reversed() else byField).then(byName)
    }
