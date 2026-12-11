package studio.gooofy.arclight.features.playback.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.domain.PlaybackRepository

sealed interface PlayerState {
    data object Preparing : PlayerState
    data class Ready(val plan: PlaybackPlan) : PlayerState
    data class Failed(val error: AppError) : PlayerState
}

class PlayerViewModel(
    private val sourceId: SourceId,
    private val itemId: ItemId,
    private val capabilities: DeviceCapabilities,
    private val repository: PlaybackRepository,
    private val planner: PlaybackPlanner,
) : ViewModel() {
    private val _state = MutableStateFlow<PlayerState>(PlayerState.Preparing)

    val state: StateFlow<PlayerState> = _state.asStateFlow()

    init {
        viewModelScope.launch { _state.value = prepare() }
    }

    private suspend fun prepare(): PlayerState = try {
        val item = repository.item(sourceId, itemId)
        val version = item.versions.firstOrNull() ?: throw AppException(AppError.Unexpected("No playable version"))
        val endpoint = repository.streamEndpoint(sourceId, item, version)
        PlayerState.Ready(planner.plan(item, version, endpoint, capabilities))
    } catch (e: AppException) {
        PlayerState.Failed(e.error)
    }
}
