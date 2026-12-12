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
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.domain.PlaybackReporter
import studio.gooofy.arclight.features.playback.domain.PlaybackRepository
import studio.gooofy.arclight.features.playback.domain.ProgressTracker

sealed interface PlayerState {
    data object Preparing : PlayerState
    data class Ready(val plan: PlaybackPlan) : PlayerState
    data class Failed(val error: AppError) : PlayerState
}

sealed interface PlayerAction {
    data class Progressed(val positionSeconds: Double, val isPlaying: Boolean) : PlayerAction
}

class PlayerViewModel(
    private val sourceId: SourceId,
    private val itemId: ItemId,
    private val capabilities: DeviceCapabilities,
    private val repository: PlaybackRepository,
    private val planner: PlaybackPlanner,
    private val reporter: PlaybackReporter,
) : ViewModel() {
    private val _state = MutableStateFlow<PlayerState>(PlayerState.Preparing)
    private var tracker: ProgressTracker? = null

    val state: StateFlow<PlayerState> = _state.asStateFlow()

    init {
        viewModelScope.launch { _state.value = prepare() }
    }

    fun onAction(action: PlayerAction) {
        when (action) {
            is PlayerAction.Progressed -> tracker?.update(action.positionSeconds, action.isPlaying)?.let(::report)
        }
    }

    override fun onCleared() {
        tracker?.stop()?.let(::report)
    }

    private suspend fun prepare(): PlayerState = try {
        val item = repository.item(sourceId, itemId)
        val version = item.versions.firstOrNull() ?: throw AppException(AppError.Unexpected("No playable version"))
        val endpoint = repository.streamEndpoint(sourceId, item, version)
        tracker = ProgressTracker(item.id, version.id)
        PlayerState.Ready(planner.plan(item, version, endpoint, capabilities))
    } catch (e: AppException) {
        PlayerState.Failed(e.error)
    }

    private fun report(report: PlaybackReport) = reporter.report(sourceId, report)
}
