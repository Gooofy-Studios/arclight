package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.PersonProfile
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.refreshes

sealed interface PersonState {
    data object Loading : PersonState
    data class Failed(val error: AppError) : PersonState
    data class Ready(val person: PersonProfile, val movies: List<MediaItem>, val shows: List<MediaItem>) : PersonState {
        val facts: List<String>
            get() = listOfNotNull(
                person.born?.let { listOfNotNull("Born ${it.label}", person.birthPlace?.trim()).joinToString(" in ") },
                person.died?.let { "Died ${it.label}" },
            )
        val isEmpty: Boolean get() = movies.isEmpty() && shows.isEmpty()
    }
}

class PersonViewModel(
    private val sourceId: SourceId,
    private val personId: ItemId,
    private val repository: LibraryRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<PersonState>(PersonState.Loading)

    val state: StateFlow<PersonState> = _state.asStateFlow()

    init {
        load()
        viewModelScope.launch { repository.refreshes.collect { load() } }
    }

    private fun load() {
        viewModelScope.launch {
            _state.value = try {
                fetch()
            } catch (e: AppException) {
                (_state.value as? PersonState.Ready) ?: PersonState.Failed(e.error)
            }
        }
    }

    private suspend fun fetch() = coroutineScope {
        val person = async { repository.person(sourceId, personId) }
        val items = repository.personItems(sourceId, personId)
        PersonState.Ready(
            person = person.await(),
            movies = items.filter { it.type == MediaItemType.Movie },
            shows = items.filter { it.type == MediaItemType.Series },
        )
    }
}
