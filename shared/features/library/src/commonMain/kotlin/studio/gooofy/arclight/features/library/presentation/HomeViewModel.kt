package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.player.TitleLists
import studio.gooofy.arclight.core.player.WatchHistory
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.domain.HiddenItem
import studio.gooofy.arclight.features.library.domain.HomeLayout
import studio.gooofy.arclight.features.library.domain.HomeLayoutRepository
import studio.gooofy.arclight.features.library.domain.HomeReadiness
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.domain.HomeRowSetting
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.ListedTitles
import studio.gooofy.arclight.features.library.domain.UnifiedLibraryRepository
import studio.gooofy.arclight.features.library.domain.UnifiedTitles
import studio.gooofy.arclight.features.library.domain.isLandscape
import studio.gooofy.arclight.features.library.domain.withoutHidden
import studio.gooofy.arclight.features.library.domain.playTarget
import studio.gooofy.arclight.features.library.domain.refreshes
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

data class ServerSection(
    val sourceId: SourceId,
    val name: String,
    val kind: SourceKind,
    val libraries: List<Library> = emptyList(),
    val error: AppError? = null,
    val isConnecting: Boolean = false,
)

sealed interface HomeSection {
    val row: HomeRow
    val items: List<MediaItem>

    data class ContinueWatching(override val items: List<MediaItem>) : HomeSection {
        override val row: HomeRow get() = HomeRow.ContinueWatching
    }

    data class Items(
        override val row: HomeRow,
        override val items: List<MediaItem>,
        val seeAll: HomeSeeAll,
        val isLandscape: Boolean = false,
    ) : HomeSection {
        val title: String get() = row.title
    }
}

sealed interface HomeSeeAll {
    data class Browse(val target: BrowseTarget, val title: String) : HomeSeeAll
    data class Folder(val row: HomeRow.Folder) : HomeSeeAll
    data class Listed(val row: HomeRow.Listed) : HomeSeeAll
}

data class HomeState(
    val servers: List<ServerSection> = emptyList(),
    val sections: List<HomeSection> = emptyList(),
    val picks: List<HomePick> = emptyList(),
    val resumePicks: List<HomePick> = emptyList(),
    val serverMenu: HomeServerMenu? = null,
    val isLoading: Boolean = false,
    val hasServers: Boolean = true,
    val isBackOnAir: Boolean = false,
    val isRetrying: Boolean = false,
    val dismissedOutages: Set<SourceId> = emptySet(),
) {
    fun carouselPicks(resumes: Boolean): List<HomePick> = if (resumes) resumePicks.ifEmpty { picks } else picks

    val isOffTheAir: Boolean get() = offTheAirNotice != null

    val offTheAirNotice: String?
        get() = shownServers.unreachable.notice.takeIf { sections.isEmpty() && picks.isEmpty() && (areShownServersUnreachable || !isLoading || isRetrying) }

    val isAwaitingRows: Boolean get() = isLoading && sections.isEmpty() && !isOffTheAir

    val unreachableNotice: String? get() = servers.unreachable.notice

    val toastNotice: String?
        get() = unreachableNotice.takeUnless { isOffTheAir || isRetrying || dismissedOutages.containsAll(unreachableSources) }

    val outageNotice: String? get() = shownServers.unreachable.notice.takeIf { toastNotice == null && !isOffTheAir && !isRetrying }

    internal val areShownServersUnreachable: Boolean get() = shownServers.isNotEmpty() && shownServers.all { it.error != null }
    internal val unreachableSources: Set<SourceId> get() = servers.unreachable.map { it.sourceId }.toSet()

    private val shownServers: List<ServerSection>
        get() = serverMenu?.chosen?.let { id -> servers.filter { it.sourceId.value == id } } ?: servers
}

private val List<ServerSection>.unreachable: List<ServerSection> get() = filter { it.error != null }

private val List<ServerSection>.notice: String?
    get() = when (size) {
        0 -> null
        1 -> "Can't reach ${single().name}"
        else -> "Can't reach $size servers"
    }

sealed interface HomeAction {
    data object Refresh : HomeAction
    data object Retry : HomeAction
    data object DismissNotice : HomeAction
    data class RemoveServer(val sourceId: SourceId) : HomeAction
    data class ChooseServer(val sourceId: String?) : HomeAction
}

class HomeViewModel(
    private val repository: LibraryRepository,
    private val layout: HomeLayoutRepository,
    private val titles: UnifiedTitles,
    private val unified: UnifiedLibraryRepository,
    private val readiness: HomeReadiness = HomeReadiness(),
    private val lists: TitleLists = TitleLists.None,
    private val listed: ListedTitles = ListedTitles(repository, lists, titles),
    private val history: WatchHistory = WatchHistory.None,
) : ViewModel() {
    private val _state = MutableStateFlow(repository.sessions.value.map(::connecting).let { HomeState(servers = it, isLoading = it.isNotEmpty()) })
    private var input = HomeInput(emptyList(), null, mergesTitles = true, server = null)
    private var loaded: List<HomeSection> = emptyList()
    private val homes = mutableMapOf<SourceId, ServerHome>()
    private var loadJob: Job? = null
    private var picksSources: List<SourceId>? = null
    private var picksJob: Job? = null

    val state: StateFlow<HomeState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val mergesTitles = unified.settings.map { it.mergesTitles }.distinctUntilChanged()
            combine(repository.sessions, layout.saved, mergesTitles, layout.server) { sessions, saved, merges, server ->
                HomeInput(sessions, saved, merges, server)
            }.collectLatest {
                if (input.sessions.isNotEmpty() && it.mergesTitles != input.mergesTitles) delay(SETTING_SETTLE)
                input = it
                reload()
            }
        }
        viewModelScope.launch { layout.hidden.collect { publish(loaded) } }
        viewModelScope.launch { merge(repository.refreshes, lists.changes, history.imports).collect { reload() } }
        viewModelScope.launch { repository.changes.collect(::refreshPick) }
        viewModelScope.launch { repository.artworkServerChanges.collect { _state.value.picks.forEach { refreshPick(it.item.id) } } }
        viewModelScope.launch { state.map { it.toastNotice }.distinctUntilChanged().collectLatest(::dismissNoticeLater) }
    }

    fun onAction(action: HomeAction) {
        when (action) {
            HomeAction.Refresh -> reload()
            HomeAction.Retry -> retry()
            HomeAction.DismissNotice -> dismissNotice()
            is HomeAction.RemoveServer -> repository.removeServer(action.sourceId)
            is HomeAction.ChooseServer -> layout.chooseServer(action.sourceId)
        }
    }

    private fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load(input) }
    }

    private suspend fun awaitLoad() {
        while (loadJob?.isActive == true) loadJob?.join()
    }

    private suspend fun load(input: HomeInput) = coroutineScope {
        _state.update { state ->
            state.copy(
                servers = input.sessions.map { session -> state.servers.firstOrNull { it.sourceId == session.sourceId }?.copy(name = session.name) ?: connecting(session) },
                isLoading = true,
                hasServers = input.sessions.isNotEmpty(),
                serverMenu = HomeServerMenu.of(input.sessions, input.chosenServer),
            )
        }
        dropMissingServers(input)
        pickOnce(input.shownSessions)
        val rows = HomeRowLoader(this, repository, titles, listed)
        answers(input).onEach(::showServer).collectLatest { showRows(input, rows) }
        _state.update { it.copy(isLoading = false) }
        readiness.markReady()
    }

    private fun answers(input: HomeInput): Flow<ServerHome> = channelFlow {
        input.sessions.forEach { session -> launch { send(serverHome(session, isShown = session in input.shownSessions)) } }
    }

    private fun showServer(home: ServerHome) {
        val wasUnreachable = _state.value.unreachableNotice != null
        homes[home.section.sourceId] = home
        _state.update { state -> state.copy(servers = state.servers.map { if (it.sourceId == home.section.sourceId) home.section else it }) }
        if (home.section.error == null) _state.update { it.copy(dismissedOutages = it.dismissedOutages - home.section.sourceId) }
        if (wasUnreachable && _state.value.unreachableNotice == null) announceBackOnAir()
    }

    private suspend fun showRows(input: HomeInput, rows: HomeRowLoader) {
        val servers = input.shownSessions.mapNotNull { homes[it.sourceId] }
        val resume = continueWatching(servers)
        val content = HomeContent(servers.map { it.section }, resume)
        _state.update { state -> state.copy(resumePicks = resume.take(PICKS_SIZE).map { HomePick(it, it, isResume = true) }) }
        val settings = HomeLayout.rows(input.saved, content.libraries).filter(HomeRowSetting::shown)
        publish(settings.mapNotNull { setting -> content.fixedSection(setting.row) ?: loaded.firstOrNull { it.row == setting.row } })
        publish(rows.sections(settings, content))
        if (_state.value.sections.isNotEmpty()) readiness.markReady()
    }

    private fun dropMissingServers(input: HomeInput) {
        homes.keys.retainAll(input.sessions.map { it.sourceId }.toSet())
        val kept = if (_state.value.areShownServersUnreachable) input.shownSessions else input.sessions
        val sources = kept.map { it.sourceId }.toSet()
        publish(loaded.map { section -> section.withItems(section.items.filter { it.sourceId in sources }) })
        _state.update { state -> state.copy(picks = state.picks.from(sources), resumePicks = state.resumePicks.from(sources)) }
    }

    private fun retry() {
        if (_state.value.isRetrying) return
        _state.update { it.copy(isRetrying = true, dismissedOutages = emptySet()) }
        viewModelScope.launch {
            coroutineScope {
                launch { delay(RETRY_SHOWN_AT_LEAST) }
                reload()
                awaitLoad()
            }
            _state.update { it.copy(isRetrying = false) }
        }
    }

    private suspend fun dismissNoticeLater(notice: String?) {
        if (notice == null) return
        delay(NOTICE_SHOWN)
        dismissNotice()
    }

    private fun dismissNotice() {
        _state.update { it.copy(dismissedOutages = it.unreachableSources) }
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
        picksJob?.cancel()
        picksJob = viewModelScope.launch { loadPicks(sources) }
    }

    private suspend fun loadPicks(sources: List<SourceId>) = coroutineScope {
        val candidates = sources.map { async { itemsOrEmpty { repository.unwatchedPicks(it, PICKS_SIZE) } } }
        withTimeoutOrNull(PICKS_WAIT) { candidates.awaitAll() }
        val (answered, late) = candidates.partition { it.isCompleted }
        showPicks(answered.awaitAll().flatten())
        late.forEach { launch { it.await().let { items -> if (_state.value.picks.isEmpty()) showPicks(items) } } }
    }

    private suspend fun showPicks(candidates: List<MediaItem>) {
        val items = titles.merge(candidates.shuffled()).take(PICKS_SIZE)
        _state.update { it.copy(picks = items.map { item -> HomePick(item, item.takeIf { it.isPlayable }) }) }
        val picks = coroutineScope { items.map { async { HomePick(it, playTargetOrNull(it)) } }.awaitAll() }
        _state.update { it.copy(picks = picks) }
    }

    private suspend fun refreshPick(id: ItemId) {
        val stale = _state.value.picks.firstOrNull { it.item.id == id }?.item ?: return
        val fresh = try {
            repository.item(stale.sourceId, id).copy(suggestion = stale.suggestion, copies = stale.copies)
        } catch (_: AppException) {
            return
        }
        _state.update { state -> state.copy(picks = state.picks.map { if (it.item.id == id && it.item.sourceId == stale.sourceId) it.copy(item = fresh) else it }) }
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

    private suspend fun continueWatching(servers: List<ServerHome>): List<MediaItem> {
        val resume = servers.flatMap { it.continueWatching }.sortedByDescending { it.userData.lastPlayedAt }
        val all = (resume + servers.flatMap { it.nextUp }).distinctBy { it.sourceId to it.id }
        return titles.merge(all, onePerShow = true).take(CONTINUE_WATCHING_SIZE)
    }

    private suspend fun serverHome(session: SourceSession, isShown: Boolean): ServerHome =
        if (isShown) shownServerHome(session) else ServerHome(section(session))

    private suspend fun shownServerHome(session: SourceSession): ServerHome = coroutineScope {
        val section = async { section(session) }
        val continueWatching = async { itemsOrEmpty { repository.continueWatching(session.sourceId) } }
        val nextUp = async { itemsOrEmpty { repository.nextUp(session.sourceId, ROW_SIZE) } }
        if (section.await().error == AppError.Unreachable) {
            coroutineContext.cancelChildren()
            return@coroutineScope ServerHome(section.await())
        }
        ServerHome(section.await(), continueWatching.await(), nextUp.await())
    }

    private suspend fun section(session: SourceSession): ServerSection = try {
        ServerSection(session.sourceId, session.name, session.kind, repository.libraries(session.sourceId))
    } catch (e: AppException) {
        ServerSection(session.sourceId, session.name, session.kind, error = e.error)
    }

    private fun connecting(session: SourceSession) = ServerSection(session.sourceId, session.name, session.kind, isConnecting = true)

    private data class HomeInput(
        val sessions: List<SourceSession>,
        val saved: List<HomeRowSetting>?,
        val mergesTitles: Boolean,
        private val server: String?,
    ) {
        val chosenServer: String? get() = sessions.chosenServer(server)
        val shownSessions: List<SourceSession> get() = sessions.shown(server)
    }

    private data class ServerHome(
        val section: ServerSection,
        val continueWatching: List<MediaItem> = emptyList(),
        val nextUp: List<MediaItem> = emptyList(),
    )

    private companion object {
        val BACK_ON_AIR_SHOWN = 3.seconds
        val NOTICE_SHOWN = 6.seconds
        val SETTING_SETTLE = 400.milliseconds
        val RETRY_SHOWN_AT_LEAST = 1.seconds
        val PICKS_WAIT = 1500.milliseconds
        const val CONTINUE_WATCHING_SIZE = 50
        const val PICKS_SIZE = 12
    }
}

private fun List<HomePick>.from(sources: Set<SourceId>): List<HomePick> = filter { it.item.sourceId in sources }

private fun HomeSection.without(hidden: Set<HiddenItem>): HomeSection = withItems(items.withoutHidden(row, hidden))

private fun HomeSection.withItems(items: List<MediaItem>): HomeSection = when (this) {
    is HomeSection.ContinueWatching -> copy(items = items)
    is HomeSection.Items -> copy(items = items)
}
