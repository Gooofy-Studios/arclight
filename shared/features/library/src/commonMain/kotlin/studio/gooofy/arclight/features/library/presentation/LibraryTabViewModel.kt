package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.features.library.domain.HomeLibraries
import studio.gooofy.arclight.features.library.domain.LibraryGroup
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.LibrarySegment
import studio.gooofy.arclight.features.library.domain.LibrarySegments
import studio.gooofy.arclight.features.library.domain.SegmentPin

data class LibraryTabState(
    val segments: List<LibrarySegment> = emptyList(),
    val selected: Int = 0,
    val isLoading: Boolean = true,
    val isWide: Boolean = false,
    val hasFavorites: Boolean = false,
) {
    val segment: LibrarySegment? get() = segments.getOrNull(selected)
    val pinned: List<SegmentOption> get() = options.filter { it.segment.isPinned }.ifEmpty { options.take(PINNED_FALLBACK) }
    val more: List<SegmentOption> get() = options - pinned.toSet()
    val moreLabel: String get() = more.firstOrNull { it.index == selected }?.segment?.title ?: "More"
    val isMoreSelected: Boolean get() = more.any { it.index == selected }

    private val options: List<SegmentOption> get() = segments.mapIndexed(::SegmentOption)
    private val LibrarySegment.isPinned: Boolean get() = pin == SegmentPin.Always || (isWide && pin == SegmentPin.Wide)

    private companion object {
        const val PINNED_FALLBACK = 2
    }
}

data class SegmentEmptyState(val title: String, val message: String?, val canCreateCollection: Boolean)

val LibrarySegment.emptyState: SegmentEmptyState
    get() = if (MediaItemType.Collection in target.itemTypes) {
        SegmentEmptyState(
            "No collections yet",
            "Collections from your server show up here. You can also make your own from any movie's menu.",
            canCreateCollection = true,
        )
    } else {
        SegmentEmptyState("Nothing in $title yet", message = null, canCreateCollection = false)
    }

sealed interface LibraryTabAction {
    data class Select(val index: Int) : LibraryTabAction
    data class ChangeWidth(val isWide: Boolean) : LibraryTabAction
    data object Refresh : LibraryTabAction
}

class LibraryTabViewModel(private val repository: LibraryRepository) : ViewModel() {
    private val _state = MutableStateFlow(LibraryTabState())
    private val libraries = mutableMapOf<SourceId, List<Library>>()
    private var chosenTitle: String? = null
    private var loadJob: Job? = null

    val state: StateFlow<LibraryTabState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.sessions.collect { sessions ->
                _state.update { it.copy(hasFavorites = sessions.any { session -> session.kind.hasFavorites }) }
                reload()
            }
        }
        viewModelScope.launch {
            repository.reconnected.collect { reload() }
        }
    }

    fun onAction(action: LibraryTabAction) {
        when (action) {
            is LibraryTabAction.Select -> select(action.index)
            is LibraryTabAction.ChangeWidth -> _state.update { it.copy(isWide = action.isWide) }
            LibraryTabAction.Refresh -> reload()
        }
    }

    private fun select(index: Int) {
        _state.update { it.copy(selected = index.coerceIn(0, (it.segments.size - 1).coerceAtLeast(0))) }
        chosenTitle = _state.value.segment?.title
    }

    private fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load(repository.sessions.value) }
    }

    private suspend fun load(sessions: List<SourceSession>) {
        _state.update { it.copy(isLoading = true) }
        libraries.keys.retainAll(sessions.map { it.sourceId }.toSet())
        showSegments(sessions)
        coroutineScope {
            sessions.forEach { session ->
                launch {
                    libraries[session.sourceId] = HomeLibraries.librariesOrEmpty(repository, session)
                    showSegments(sessions)
                }
            }
        }
        _state.update { it.copy(isLoading = false) }
    }

    private fun showSegments(sessions: List<SourceSession>) {
        val segments = LibrarySegments.from(LibraryGroup.group(sessions.flatMap { libraries[it.sourceId].orEmpty() }))
        val selected = segments.indexOfFirst { it.title == chosenTitle }.coerceAtLeast(0)
        _state.update { it.copy(segments = segments, selected = selected) }
    }
}

data class SegmentOption(val index: Int, val segment: LibrarySegment)
