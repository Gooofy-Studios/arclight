package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.domain.HiddenItem
import studio.gooofy.arclight.features.library.domain.HomeLayout
import studio.gooofy.arclight.features.library.domain.HomeLayoutRepository
import studio.gooofy.arclight.features.library.domain.HomeReadiness
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.domain.HomeRowSetting
import studio.gooofy.arclight.features.library.domain.LibraryGroup
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.UnifiedLibraryRepository
import studio.gooofy.arclight.features.library.domain.UnifiedTitles
import studio.gooofy.arclight.features.library.domain.withoutHidden
import studio.gooofy.arclight.features.library.domain.itemId
import studio.gooofy.arclight.features.library.domain.playTarget
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

data class ServerSection(
    val sourceId: SourceId,
    val name: String,
    val libraries: List<Library> = emptyList(),
    val error: AppError? = null,
)

sealed interface HomeSection {
    val row: HomeRow
    val items: List<MediaItem>

    data class ContinueWatching(override val items: List<MediaItem>) : HomeSection {
        override val row: HomeRow get() = HomeRow.ContinueWatching
    }

    data class Items(override val row: HomeRow, override val items: List<MediaItem>, val seeAll: HomeSeeAll) : HomeSection {
        val title: String get() = row.title
    }
}

sealed interface HomeSeeAll {
    data class Browse(val target: BrowseTarget, val title: String) : HomeSeeAll
    data class Folder(val row: HomeRow.Folder) : HomeSeeAll
}

data class HomeState(
    val servers: List<ServerSection> = emptyList(),
    val sections: List<HomeSection> = emptyList(),
    val picks: List<HomePick> = emptyList(),
    val isLoading: Boolean = false,
    val hasServers: Boolean = true,
    val isBackOnAir: Boolean = false,
    val isRetrying: Boolean = false,
) {
    val isOffTheAir: Boolean
        get() = unreachableNotice != null && sections.isEmpty() && picks.isEmpty() && (!isLoading || isRetrying)

    val unreachableNotice: String?
        get() {
            val failed = servers.filter { it.error != null }
            return when (failed.size) {
                0 -> null
                1 -> "Can't reach ${failed.single().name}"
                else -> "Can't reach ${failed.size} servers"
            }
        }
}

sealed interface HomeAction {
    data object Refresh : HomeAction
    data object Retry : HomeAction
    data class RemoveServer(val sourceId: SourceId) : HomeAction
}

class HomeViewModel(
    private val repository: LibraryRepository,
    private val layout: HomeLayoutRepository,
    private val pro: ProAccess,
    private val titles: UnifiedTitles,
    private val unified: UnifiedLibraryRepository,
    private val readiness: HomeReadiness = HomeReadiness(),
) : ViewModel() {
    private val _state = MutableStateFlow(HomeState())
    private var input = HomeInput(emptyList(), null, mergesTitles = true)
    private var loaded: List<HomeSection> = emptyList()
    private var picksSources: List<SourceId>? = null
    private var picksJob: Job? = null

    val state: StateFlow<HomeState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val mergesTitles = unified.settings.map { it.mergesTitles }.distinctUntilChanged()
            combine(repository.sessions, layout.saved, pro.isPro.distinctUntilChanged(), mergesTitles) { sessions, saved, isPro, merges ->
                HomeInput(sessions, saved.takeIf { isPro }, merges)
            }.collectLatest {
                if (input.sessions.isNotEmpty() && it.mergesTitles != input.mergesTitles) delay(SETTING_SETTLE)
                input = it
                load(it)
            }
        }
        viewModelScope.launch { layout.hidden.collect { publish(loaded) } }
        viewModelScope.launch { repository.changes.collectLatest { load(input) } }
    }

    fun onAction(action: HomeAction) {
        when (action) {
            HomeAction.Refresh -> viewModelScope.launch { load(input) }
            HomeAction.Retry -> retry()
            is HomeAction.RemoveServer -> repository.removeServer(action.sourceId)
        }
    }

    private suspend fun load(input: HomeInput) {
        _state.update { it.copy(isLoading = true, hasServers = input.sessions.isNotEmpty()) }
        pickOnce(input.sessions)
        val servers = coroutineScope { input.sessions.map { async { serverHome(it) } }.awaitAll() }
        val content = HomeContent(servers, input.sessions, continueWatching(servers))
        val rows = HomeLayout.rows(input.saved, content.libraries).filter(HomeRowSetting::shown).map(HomeRowSetting::row)
        val wasUnreachable = _state.value.unreachableNotice != null
        _state.update { it.copy(servers = servers.map(ServerHome::section)) }
        if (wasUnreachable && _state.value.unreachableNotice == null) announceBackOnAir()
        publish(rows.mapNotNull { row -> content.fixedSection(row) ?: loaded.firstOrNull { it.row == row } })
        val sections = coroutineScope { rows.map { async { content.fixedSection(it) ?: itemsSection(it, content) } }.awaitAll() }
        publish(sections.filterNotNull())
        _state.update { it.copy(isLoading = false) }
        readiness.markReady()
    }

    private fun retry() {
        if (_state.value.isRetrying) return
        _state.update { it.copy(isRetrying = true) }
        viewModelScope.launch {
            coroutineScope {
                launch { delay(RETRY_SHOWN_AT_LEAST) }
                load(input)
            }
            _state.update { it.copy(isRetrying = false) }
        }
    }

    private fun announceBackOnAir() {
        _state.update { it.copy(isBackOnAir = true) }
        viewModelScope.launch {
            delay(BACK_ON_AIR_SHOWN)
            _state.update { it.copy(isBackOnAir = false) }
        }
    }

    private fun pickOnce(sessions: List<SourceSession>) {
        val sources = sessions.map { it.sourceId }
        val hasPicks = _state.value.picks.isNotEmpty() || picksJob?.isActive == true
        if (sources == picksSources && hasPicks) return
        picksSources = sources
        picksJob = viewModelScope.launch { loadPicks(sources) }
    }

    private suspend fun loadPicks(sources: List<SourceId>) {
        val candidates = coroutineScope { sources.map { async { rowOrEmpty { repository.unwatchedPicks(it, PICKS_SIZE) } } }.awaitAll() }
        val items = titles.merge(candidates.flatten().shuffled()).take(PICKS_SIZE)
        _state.update { it.copy(picks = items.map { item -> HomePick(item, item.takeIf { it.isPlayable }) }) }
        val picks = coroutineScope { items.map { async { HomePick(it, playTargetOrNull(it)) } }.awaitAll() }
        _state.update { it.copy(picks = picks) }
    }

    private suspend fun playTargetOrNull(item: MediaItem): MediaItem? = try {
        repository.playTarget(item)
    } catch (_: AppException) {
        null
    }

    private fun publish(sections: List<HomeSection>) {
        loaded = sections
        val hidden = layout.hidden.value.filter { it.row.isCustom }.toSet()
        val visible = sections.map { it.without(hidden) }
        _state.update { it.copy(sections = visible.filter { it.items.isNotEmpty() }) }
    }

    private suspend fun itemsSection(row: HomeRow, content: HomeContent): HomeSection? = when (row) {
        is HomeRow.RecentlyAdded -> content.library(row.library)?.let { section(row, recentlyAdded(it), it.seeAll(row.title)) }
        is HomeRow.Filtered -> content.library(row.library)?.let { section(row, filtered(it, row), it.seeAll(row.title, row.filters)) }
        is HomeRow.Folder -> if (content.hasSource(row.sourceId)) section(row, folderItems(row), HomeSeeAll.Folder(row)) else null
        else -> null
    }

    private fun section(row: HomeRow, items: List<MediaItem>, seeAll: HomeSeeAll): HomeSection? =
        items.takeIf { it.isNotEmpty() }?.let { HomeSection.Items(row, it, seeAll) }

    private fun LibraryGroup.seeAll(title: String, filters: ItemFilters = ItemFilters()) =
        HomeSeeAll.Browse(browseTarget.copy(defaultSort = NEWEST, filters = filters), title)

    private suspend fun recentlyAdded(library: LibraryGroup): List<MediaItem> =
        newest(library) { rowOrEmpty { repository.recentlyAdded(it.sourceId, it.itemId) } }

    private suspend fun filtered(library: LibraryGroup, row: HomeRow.Filtered): List<MediaItem> =
        newest(library) { rowOrEmpty { repository.items(it.sourceId, it.itemId, 0, library.browseTarget.itemTypes, NEWEST, row.filters).items } }

    private suspend fun folderItems(row: HomeRow.Folder): List<MediaItem> = rowOrEmpty {
        val sourceId = SourceId(row.sourceId)
        val itemId = ItemId(row.itemId)
        val items = if (row.isPlaylist) repository.playlistItems(sourceId, itemId) else repository.items(sourceId, itemId, 0, sort = RELEASE_ORDER).items
        items.take(ROW_SIZE)
    }

    private suspend fun newest(library: LibraryGroup, load: suspend (Library) -> List<MediaItem>): List<MediaItem> = coroutineScope {
        titles.merge(library.libraries.map { async { load(it) } }.awaitAll().flatten().sortedByDescending { it.addedAt }).take(ROW_SIZE)
    }

    private suspend fun continueWatching(servers: List<ServerHome>): List<MediaItem> {
        val resume = servers.flatMap { it.continueWatching }.sortedByDescending { it.userData.lastPlayedAt }
        val all = (resume + servers.flatMap { it.nextUp }).distinctBy { it.sourceId to it.id }
        return titles.merge(all, onePerShow = true).take(CONTINUE_WATCHING_SIZE)
    }

    private suspend fun serverHome(session: SourceSession): ServerHome = coroutineScope {
        val continueWatching = async { rowOrEmpty { repository.continueWatching(session.sourceId) } }
        val nextUp = async { rowOrEmpty { repository.nextUp(session.sourceId, ROW_SIZE) } }
        ServerHome(section(session), continueWatching.await(), nextUp.await())
    }

    private suspend fun section(session: SourceSession): ServerSection = try {
        ServerSection(session.sourceId, session.name, repository.libraries(session.sourceId))
    } catch (e: AppException) {
        ServerSection(session.sourceId, session.name, error = e.error)
    }

    private inline fun rowOrEmpty(load: () -> List<MediaItem>): List<MediaItem> = try {
        load()
    } catch (_: AppException) {
        emptyList()
    }

    private data class HomeInput(val sessions: List<SourceSession>, val saved: List<HomeRowSetting>?, val mergesTitles: Boolean)

    private class HomeContent(
        servers: List<ServerHome>,
        private val sessions: List<SourceSession>,
        private val continueWatching: List<MediaItem>,
    ) {
        val libraries = LibraryGroup.group(servers.flatMap { it.section.libraries })

        fun fixedSection(row: HomeRow): HomeSection? = when (row) {
            HomeRow.ContinueWatching -> HomeSection.ContinueWatching(continueWatching)
            else -> null
        }

        fun library(name: String): LibraryGroup? = libraries.firstOrNull { it.name.equals(name, ignoreCase = true) }

        fun hasSource(sourceId: String): Boolean = sessions.any { it.sourceId.value == sourceId }
    }

    private data class ServerHome(
        val section: ServerSection,
        val continueWatching: List<MediaItem>,
        val nextUp: List<MediaItem>,
    )

    private companion object {
        val BACK_ON_AIR_SHOWN = 3.seconds
        val SETTING_SETTLE = 400.milliseconds
        val RETRY_SHOWN_AT_LEAST = 1.seconds
        const val CONTINUE_WATCHING_SIZE = 50
        const val ROW_SIZE = 20
        const val PICKS_SIZE = 12
        val NEWEST = ItemSort(SortField.DateAdded)
        val RELEASE_ORDER = ItemSort(SortField.ReleaseDate, descending = false)
    }
}


private fun HomeSection.without(hidden: Set<HiddenItem>): HomeSection {
    val visible = items.withoutHidden(row, hidden)
    return when (this) {
        is HomeSection.ContinueWatching -> copy(items = visible)
        is HomeSection.Items -> copy(items = visible)
    }
}
