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
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.refreshes

sealed interface PlaylistState {
    data object Loading : PlaylistState
    data class Failed(val error: AppError) : PlaylistState
    data class Ready(val playlist: MediaItem, val items: List<MediaItem>) : PlaylistState {
        val startItem: MediaItem? get() = items.firstOrNull { !it.userData.played } ?: items.firstOrNull()
        val start: PlaybackStart get() = PlaybackStart(playlistId = playlist.id)
    }
}

sealed interface PlaylistAction {
    data object Refresh : PlaylistAction
}

class PlaylistViewModel(
    private val sourceId: SourceId,
    private val playlistId: ItemId,
    private val repository: LibraryRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<PlaylistState>(PlaylistState.Loading)

    val state: StateFlow<PlaylistState> = _state.asStateFlow()

    init {
        load()
        viewModelScope.launch { repository.refreshes.collect { load() } }
    }

    fun onAction(action: PlaylistAction) {
        when (action) {
            PlaylistAction.Refresh -> load()
        }
    }

    private fun load() {
        viewModelScope.launch {
            _state.value = try {
                fetch()
            } catch (e: AppException) {
                (_state.value as? PlaylistState.Ready) ?: PlaylistState.Failed(e.error)
            }
        }
    }

    private suspend fun fetch() = coroutineScope {
        val playlist = async { repository.item(sourceId, playlistId) }
        val items = repository.playlistItems(sourceId, playlistId).filter { it.isPlayable }
        PlaylistState.Ready(playlist.await(), items)
    }
}
