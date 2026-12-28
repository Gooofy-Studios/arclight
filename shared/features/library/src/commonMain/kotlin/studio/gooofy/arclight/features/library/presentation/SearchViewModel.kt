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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.withCopies
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.SearchHistory
import studio.gooofy.arclight.features.library.domain.UnifiedTitles
import studio.gooofy.arclight.features.library.domain.playTarget

enum class SearchFilter(val label: String) { All("All"), Movies("Movies"), Shows("Shows"), People("People") }

data class SearchState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.All,
    val titles: List<SearchHit> = emptyList(),
    val episodeHits: List<SearchHit> = emptyList(),
    val people: List<PersonHit> = emptyList(),
    val bestMatch: BestMatch? = null,
    val genres: List<GenreTile> = emptyList(),
    val recentTerms: List<String> = emptyList(),
    val serverNames: List<String> = emptyList(),
    val searchedQuery: String? = null,
    val isSearching: Boolean = false,
    val error: AppError? = null,
) {
    val hasQuery: Boolean get() = query.isNotBlank()
    val shownBestMatch: BestMatch? get() = bestMatch?.takeIf { allows(it.hit.item.type) }
    val movies: List<SearchHit> get() = shownTitles(MediaItemType.Movie)
    val shows: List<SearchHit> get() = shownTitles(MediaItemType.Series)
    val episodes: List<SearchHit> get() = episodeHits.takeIf { allows(MediaItemType.Episode) }.orEmpty()
    val shownPeople: List<PersonHit> get() = people.takeIf { filter == SearchFilter.All || filter == SearchFilter.People }.orEmpty()
    val isEmpty: Boolean get() = shownBestMatch == null && movies.isEmpty() && shows.isEmpty() && episodes.isEmpty() && shownPeople.isEmpty()
    val isLoading: Boolean get() = isEmpty && (searchedQuery == null || isSearching)
    val showsNoMatches: Boolean get() = searchedQuery != null && !isSearching && error == null && isEmpty

    val noMatchesMessage: String
        get() = "Nothing called \"${searchedQuery.orEmpty()}\" on ${serverNames.joinedWithOr()}. Check the spelling, or try an actor or director."

    internal fun showing(fresh: MediaItem) = copy(titles = titles.showing(fresh), bestMatch = bestMatch?.let { it.copy(hit = listOf(it.hit).showing(fresh).single()) })

    private fun List<SearchHit>.showing(fresh: MediaItem) = map { if (it.item.isSameAs(fresh)) it.copy(item = fresh.withCopies(it.item.copies)) else it }

    private fun shownTitles(type: MediaItemType): List<SearchHit> =
        titles.filter { hit -> hit.item.type == type && allows(type) && shownBestMatch?.hit?.item?.isSameAs(hit.item) != true }

    private fun allows(type: MediaItemType): Boolean = when (filter) {
        SearchFilter.All -> true
        SearchFilter.Movies -> type == MediaItemType.Movie
        SearchFilter.Shows -> type != MediaItemType.Movie
        SearchFilter.People -> false
    }
}

sealed interface SearchAction {
    data class ChangeQuery(val query: String) : SearchAction
    data class ChangeFilter(val filter: SearchFilter) : SearchAction
    data class UseRecent(val term: String) : SearchAction
    data class RemoveRecent(val term: String) : SearchAction
    data object ClearRecent : SearchAction
    data object Submit : SearchAction
    data object OpenResult : SearchAction
    data object Cancel : SearchAction
}

class SearchViewModel(
    private val repository: LibraryRepository,
    private val history: SearchHistory,
    private val unified: UnifiedTitles,
) : ViewModel() {
    private val _state = MutableStateFlow(SearchState())
    private val index = SearchIndex()
    private var searchJob: Job? = null
    private var bestMatchJob: Job? = null

    val state: StateFlow<SearchState> = _state.asStateFlow()

    init {
        viewModelScope.launch { history.terms.collect { terms -> _state.update { it.copy(recentTerms = terms) } } }
        viewModelScope.launch {
            repository.sessions.collect { sessions ->
                _state.update { it.copy(serverNames = sessions.map(SourceSession::name)) }
                if (index.dropMissingServers(sessions.map { it.sourceId }.toSet())) restartSearch()
                sessions.forEach { loadIndex(it.sourceId) }
            }
        }
        viewModelScope.launch { repository.changes.collect(::refreshTitle) }
        viewModelScope.launch { repository.artworkServerChanges.collect { reloadIndex() } }
    }

    fun onAction(action: SearchAction) {
        when (action) {
            is SearchAction.ChangeQuery -> changeQuery(action.query, SEARCH_DELAY_MS)
            is SearchAction.ChangeFilter -> _state.update { it.copy(filter = action.filter) }
            is SearchAction.UseRecent -> {
                changeQuery(action.term, delayMs = 0)
                history.add(action.term)
            }
            is SearchAction.RemoveRecent -> history.remove(action.term)
            SearchAction.ClearRecent -> history.clear()
            SearchAction.Submit, SearchAction.OpenResult -> history.add(_state.value.query)
            SearchAction.Cancel -> changeQuery("", delayMs = 0)
        }
    }

    private fun restartSearch() {
        val query = _state.value.query
        changeQuery("", delayMs = 0)
        changeQuery(query, delayMs = 0)
    }

    private fun reloadIndex() {
        _state.update { it.copy(bestMatch = null) }
        repository.sessions.value.forEach { loadIndex(it.sourceId) }
    }

    private fun loadIndex(sourceId: SourceId) {
        index.update(sourceId, repository.cachedTitles(sourceId))
        refreshLocalResults()
        viewModelScope.launch {
            try {
                index.update(sourceId, repository.titles(sourceId))
                index.updateLibraries(sourceId, repository.libraries(sourceId))
                refreshLocalResults()
            } catch (_: AppException) {
            }
        }
    }

    private suspend fun refreshTitle(id: ItemId) = index.find(id).forEach { stale ->
        try {
            val fresh = repository.item(stale.sourceId, id)
            index.replace(fresh)
            _state.update { it.showing(fresh) }
        } catch (_: AppException) {
        }
    }

    private fun refreshLocalResults() {
        _state.update { it.copy(genres = index.genres()) }
        val term = _state.value.query.trim()
        if (term.isNotEmpty()) showTitles(index.match(term, serverResults = emptyList()))
    }

    private fun changeQuery(query: String, delayMs: Long) {
        searchJob?.cancel()
        _state.update { it.copy(query = query) }
        val term = query.trim()
        if (term.isEmpty()) {
            bestMatchJob?.cancel()
            _state.update {
                it.copy(titles = emptyList(), episodeHits = emptyList(), people = emptyList(), bestMatch = null, searchedQuery = null, isSearching = false, error = null)
            }
            return
        }
        showTitles(index.match(term, serverResults = emptyList()))
        searchJob = viewModelScope.launch {
            delay(delayMs)
            _state.update { it.copy(isSearching = true) }
            val outcome = searchEverywhere(term)
            showTitles(index.match(term, outcome.items))
            val episodeHits = index.matchEpisodes(term, outcome.items).let { hits -> hits.keeping(unified.merge(hits.map { it.item })) }
            _state.update {
                it.copy(
                    episodeHits = episodeHits,
                    people = outcome.people.map { (sourceId, person) -> PersonHit(person, sourceId, matchName(person.name, term)) },
                    searchedQuery = term,
                    isSearching = false,
                    error = outcome.error,
                )
            }
        }
    }

    private fun showTitles(matches: List<SearchHit>) {
        val titles = matches.keeping(unified.mergeKnown(matches.map { it.item }))
        val top = titles.firstOrNull()
        val kept = _state.value.bestMatch?.takeIf { top != null && it.hit.item.isSameAs(top.item) }
        val best = top?.let { hit -> kept?.copy(hit = hit.copy(item = kept.hit.item)) ?: BestMatch(hit) }
        _state.update { it.copy(titles = titles, bestMatch = best) }
        if (top == null) bestMatchJob?.cancel() else if (kept == null) loadBestMatch(top)
    }

    private fun loadBestMatch(hit: SearchHit) {
        bestMatchJob?.cancel()
        bestMatchJob = viewModelScope.launch {
            try {
                val item = repository.item(hit.item.sourceId, hit.item.id)
                val playTarget = repository.playTarget(item)
                _state.update { state ->
                    val current = state.bestMatch?.hit ?: return@update state
                    if (!current.item.isSameAs(item)) state else state.copy(bestMatch = BestMatch(current.copy(item = item), item.badges, playTarget))
                }
            } catch (_: AppException) {
            }
        }
    }

    private suspend fun searchEverywhere(term: String): SearchOutcome {
        val perServer = coroutineScope {
            repository.sessions.value.map { session ->
                async {
                    try {
                        Result.success(searchServer(session.sourceId, term))
                    } catch (e: AppException) {
                        Result.failure(e)
                    }
                }
            }.awaitAll()
        }
        val found = perServer.mapNotNull { it.getOrNull() }
        val error = perServer.takeIf { results -> results.isNotEmpty() && results.all { it.isFailure } }
            ?.firstNotNullOfOrNull { (it.exceptionOrNull() as? AppException)?.error }
        return SearchOutcome(found.flatMap { it.first }, found.flatMap { it.second }, error)
    }

    private suspend fun searchServer(sourceId: SourceId, term: String) = coroutineScope {
        val people = async { repository.people(sourceId, term).map { sourceId to it } }
        repository.search(sourceId, term) to people.await()
    }

    private data class SearchOutcome(val items: List<MediaItem>, val people: List<Pair<SourceId, Person>>, val error: AppError?)

    private companion object {
        const val SEARCH_DELAY_MS = 350L
    }
}

private fun List<String>.joinedWithOr(): String = when (size) {
    0 -> "your servers"
    1 -> single()
    else -> dropLast(1).joinToString(", ") + " or " + last()
}
