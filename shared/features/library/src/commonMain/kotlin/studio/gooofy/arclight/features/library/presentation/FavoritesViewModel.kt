package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.refreshes

data class FavoritesSection(val title: String, val items: List<MediaItem>)

data class FavoritesState(
    val sections: List<FavoritesSection> = emptyList(),
    val isLoading: Boolean = true,
    val error: AppError? = null,
) {
    val isEmpty: Boolean get() = sections.isEmpty() && !isLoading && error == null
    val emptyTitle: String get() = "No favorites yet"
    val emptyMessage: String get() = "Hold any poster and choose Add to favorites to see it here."
}

sealed interface FavoritesAction {
    data object Retry : FavoritesAction
}

class FavoritesViewModel(private val repository: LibraryRepository) : ViewModel() {
    private val _state = MutableStateFlow(FavoritesState())

    val state: StateFlow<FavoritesState> = _state.asStateFlow()

    init {
        viewModelScope.launch { repository.sessions.collect { load() } }
        viewModelScope.launch { repository.refreshes.collect { load() } }
    }

    fun onAction(action: FavoritesAction) {
        when (action) {
            FavoritesAction.Retry -> load()
        }
    }

    private fun load() {
        viewModelScope.launch {
            val outcome = favoritesEverywhere()
            _state.update { it.copy(sections = sectioned(outcome.getOrDefault(emptyList())), isLoading = false, error = outcome.errorOrNull()) }
        }
    }

    private suspend fun favoritesEverywhere(): Result<List<MediaItem>> {
        val perServer = coroutineScope {
            repository.sessions.value.map { session ->
                async {
                    try {
                        Result.success(repository.favorites(session.sourceId))
                    } catch (e: AppException) {
                        Result.failure(e)
                    }
                }
            }.awaitAll()
        }
        val failed = perServer.isNotEmpty() && perServer.all { it.isFailure }
        return if (failed) perServer.first() else Result.success(perServer.flatMap { it.getOrDefault(emptyList()) })
    }

    private fun sectioned(items: List<MediaItem>): List<FavoritesSection> =
        SECTIONS.mapNotNull { (type, title) ->
            items.filter { it.type == type }.takeIf { it.isNotEmpty() }?.let { FavoritesSection(title, it) }
        }

    private companion object {
        val SECTIONS = listOf(
            MediaItemType.Movie to "Movies",
            MediaItemType.Series to "Shows",
            MediaItemType.Episode to "Episodes",
            MediaItemType.Collection to "Collections",
        )
    }
}

private fun Result<*>.errorOrNull(): AppError? = (exceptionOrNull() as? AppException)?.error
