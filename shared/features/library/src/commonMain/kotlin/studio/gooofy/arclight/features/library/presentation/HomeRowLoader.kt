package studio.gooofy.arclight.features.library.presentation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.domain.HomeRowSetting
import studio.gooofy.arclight.features.library.domain.LibraryGroup
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.ListedTitles
import studio.gooofy.arclight.features.library.domain.UnifiedTitles
import studio.gooofy.arclight.features.library.domain.isLandscape
import studio.gooofy.arclight.features.library.domain.itemId
import kotlin.time.Duration.Companion.seconds

internal const val ROW_SIZE = 20

internal class HomeContent(servers: List<ServerSection>, private val continueWatching: List<MediaItem>) {
    val sources: List<SourceId> = servers.filter { it.error == null }.map { it.sourceId }
    val libraries: List<LibraryGroup> = LibraryGroup.group(servers.flatMap { it.libraries })

    fun fixedSection(row: HomeRow): HomeSection? = when (row) {
        HomeRow.ContinueWatching -> HomeSection.ContinueWatching(continueWatching)
        else -> null
    }

    fun library(name: String): LibraryGroup? = libraries.firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun hasSource(sourceId: String): Boolean = sources.any { it.value == sourceId }
}

internal class HomeRowLoader(
    private val scope: CoroutineScope,
    private val repository: LibraryRepository,
    private val titles: UnifiedTitles,
    private val listed: ListedTitles,
) {
    private val requests = mutableMapOf<Any, Deferred<List<MediaItem>>>()

    suspend fun sections(settings: List<HomeRowSetting>, content: HomeContent): List<HomeSection> = coroutineScope {
        settings.map { async { content.fixedSection(it.row) ?: itemsSection(it, content) } }.awaitAll().filterNotNull()
    }

    private suspend fun itemsSection(setting: HomeRowSetting, content: HomeContent): HomeSection? = when (val row = setting.row) {
        is HomeRow.RecentlyAdded -> content.library(row.library)?.let { section(setting, recentlyAdded(it), it.seeAll(row.title)) }
        is HomeRow.Filtered -> content.library(row.library)?.let { section(setting, filtered(it, row), it.seeAll(row.title, row.filters)) }
        is HomeRow.Folder -> if (content.hasSource(row.sourceId)) section(setting, folderItems(row), HomeSeeAll.Folder(row)) else null
        is HomeRow.Listed -> section(setting, listedItems(row, content.sources), HomeSeeAll.Listed(row))
        else -> null
    }

    private fun section(setting: HomeRowSetting, items: List<MediaItem>, seeAll: HomeSeeAll): HomeSection? =
        items.takeIf { it.isNotEmpty() }?.let { HomeSection.Items(setting.row, it, seeAll, setting.poster.isLandscape(it)) }

    private fun LibraryGroup.seeAll(title: String, filters: ItemFilters = ItemFilters()) =
        HomeSeeAll.Browse(browseTarget.copy(defaultSort = NEWEST, filters = filters), title)

    private suspend fun recentlyAdded(library: LibraryGroup): List<MediaItem> =
        newest(library) { once(it) { repository.recentlyAdded(it.sourceId, it.itemId) } }

    private suspend fun filtered(library: LibraryGroup, row: HomeRow.Filtered): List<MediaItem> =
        newest(library) { once(row to it) { repository.items(it.sourceId, it.itemId, 0, library.browseTarget.itemTypes, NEWEST, row.filters).items } }

    private suspend fun folderItems(row: HomeRow.Folder): List<MediaItem> = once(row) {
        val sourceId = SourceId(row.sourceId)
        val itemId = ItemId(row.itemId)
        val items = if (row.isPlaylist) repository.playlistItems(sourceId, itemId) else repository.items(sourceId, itemId, 0, sort = RELEASE_ORDER).items
        items.take(ROW_SIZE)
    }

    private suspend fun listedItems(row: HomeRow.Listed, sources: List<SourceId>): List<MediaItem> = once(row to sources) {
        withTimeoutOrNull(LIST_TIMEOUT) { listed.items(row.listId, sources, ROW_SIZE) }.orEmpty()
    }

    private suspend fun newest(library: LibraryGroup, load: suspend (Library) -> List<MediaItem>): List<MediaItem> = coroutineScope {
        titles.merge(library.libraries.map { async { load(it) } }.awaitAll().flatten().sortedByDescending { it.addedAt }).take(ROW_SIZE)
    }

    private suspend fun once(request: Any, load: suspend () -> List<MediaItem>): List<MediaItem> =
        requests.getOrPut(request) { scope.async { itemsOrEmpty { load() } } }.await()

    private companion object {
        val LIST_TIMEOUT = 8.seconds
        val NEWEST = ItemSort(SortField.DateAdded)
        val RELEASE_ORDER = ItemSort(SortField.ReleaseDate, descending = false)
    }
}

internal inline fun itemsOrEmpty(load: () -> List<MediaItem>): List<MediaItem> = try {
    load()
} catch (_: AppException) {
    emptyList()
}
