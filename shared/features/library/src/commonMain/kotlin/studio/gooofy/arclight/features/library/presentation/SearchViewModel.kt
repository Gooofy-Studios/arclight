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
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.SearchHistory

enum class SearchFilter(val label: String) { All("All"), Movies("Movies"), Shows("Shows") }

data class SearchState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.All,
    val results: List<MediaItem> = emptyList(),
    val recentTerms: List<String> = emptyList(),
    val serverNames: List<String> = emptyList(),
    val searchedQuery: String? = null,
    val isSearching: Boolean = false,
    val error: AppError? = null,
) {
    val hasQuery: Boolean get() = query.isNotBlank()
    val movies: List<MediaItem> get() = shown(MediaItemType.Movie)
    val shows: List<MediaItem> get() = shown(MediaItemType.Series)
    val episodes: List<MediaItem> get() = shown(MediaItemType.Episode)
    val showsNoMatches: Boolean get() = searchedQuery != null && !isSearching && error == null && movies.isEmpty() && shows.isEmpty() && episodes.isEmpty()

    val noMatchesMessage: String
        get() = "Nothing called \"${searchedQuery.orEmpty()}\" on ${serverNames.joinedWithOr()}. Check the spelling."

    private fun shown(type: MediaItemType): List<MediaItem> {
        val allowed = when (filter) {
            SearchFilter.All -> true
            SearchFilter.Movies -> type == MediaItemType.Movie
            SearchFilter.Shows -> type != MediaItemType.Movie
        }
        return if (allowed) results.filter { it.type == type } else emptyList()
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
) : ViewModel() {
    private val _state = MutableStateFlow(SearchState())
    private var searchJob: Job? = null

    val state: StateFlow<SearchState> = _state.asStateFlow()

    init {
        viewModelScope.launch { history.terms.collect { terms -> _state.update { it.copy(recentTerms = terms) } } }
        viewModelScope.launch {
            repository.sessions.collect { sessions -> _state.update { it.copy(serverNames = sessions.map(SourceSession::name)) } }
        }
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

    private fun changeQuery(query: String, delayMs: Long) {
        searchJob?.cancel()
        _state.update { it.copy(query = query) }
        val term = query.trim()
        if (term.isEmpty()) {
            _state.update { it.copy(results = emptyList(), searchedQuery = null, isSearching = false, error = null) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(delayMs)
            _state.update { it.copy(isSearching = true) }
            val outcome = searchEverywhere(term)
            _state.update {
                it.copy(results = outcome.items, searchedQuery = term, isSearching = false, error = outcome.error)
            }
        }
    }

    private suspend fun searchEverywhere(term: String): SearchOutcome {
        val perServer = coroutineScope {
            repository.sessions.value.map { session ->
                async {
                    try {
                        Result.success(repository.search(session.sourceId, term))
                    } catch (e: AppException) {
                        Result.failure(e)
                    }
                }
            }.awaitAll()
        }
        val items = perServer.flatMap { it.getOrDefault(emptyList()) }
        val error = perServer.takeIf { results -> results.isNotEmpty() && results.all { it.isFailure } }
            ?.firstNotNullOfOrNull { (it.exceptionOrNull() as? AppException)?.error }
        return SearchOutcome(items, error)
    }

    private data class SearchOutcome(val items: List<MediaItem>, val error: AppError?)

    private companion object {
        const val SEARCH_DELAY_MS = 350L
    }
}

private fun List<String>.joinedWithOr(): String = when (size) {
    0 -> "your servers"
    1 -> single()
    else -> dropLast(1).joinToString(", ") + " or " + last()
}
