package studio.gooofy.arclight.features.playback.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.SubtitleTrack
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.domain.PlaybackReporter
import studio.gooofy.arclight.features.playback.domain.PlaybackRepository
import studio.gooofy.arclight.features.playback.domain.ProgressTracker
import studio.gooofy.arclight.features.playback.domain.SrtParser

sealed interface PlayerState {
    data object Preparing : PlayerState
    data class Ready(val plan: PlaybackPlan, val subtitles: SubtitleState = SubtitleState()) : PlayerState
    data class Failed(val error: AppError) : PlayerState
}

data class SubtitleState(val streamIndex: Int? = null, val cues: List<SubtitleCue> = emptyList()) {
    fun textAt(seconds: Double): String? = cues
        .filter { seconds >= it.startSeconds && seconds < it.endSeconds }
        .joinToString("\n") { it.text }
        .ifEmpty { null }
}

sealed interface PlayerAction {
    data class Progressed(val positionSeconds: Double, val isPlaying: Boolean) : PlayerAction
    data class SelectSubtitle(val streamIndex: Int?) : PlayerAction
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
    private var subtitleLoad: Job? = null

    val state: StateFlow<PlayerState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.value = prepare()
            (_state.value as? PlayerState.Ready)?.plan?.subtitleStreamIndex?.let(::selectSubtitle)
        }
    }

    fun onAction(action: PlayerAction) {
        when (action) {
            is PlayerAction.Progressed -> tracker?.update(action.positionSeconds, action.isPlaying)?.let(::report)
            is PlayerAction.SelectSubtitle -> selectSubtitle(action.streamIndex)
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
        val subtitleEndpoints = repository.subtitleEndpoints(sourceId, item, version)
        PlayerState.Ready(planner.plan(item, version, endpoint, subtitleEndpoints, capabilities))
    } catch (e: AppException) {
        PlayerState.Failed(e.error)
    }

    private fun selectSubtitle(streamIndex: Int?) {
        val ready = _state.value as? PlayerState.Ready ?: return
        subtitleLoad?.cancel()
        updateSubtitles(SubtitleState(streamIndex))
        val track = ready.plan.subtitleTracks.firstOrNull { it.streamIndex == streamIndex } ?: return
        subtitleLoad = viewModelScope.launch { updateSubtitles(SubtitleState(streamIndex, loadCues(track))) }
    }

    private suspend fun loadCues(track: SubtitleTrack): List<SubtitleCue> = try {
        SrtParser.parse(repository.subtitles(sourceId, track.endpoint))
    } catch (e: AppException) {
        emptyList()
    }

    private fun updateSubtitles(subtitles: SubtitleState) {
        _state.update { (it as? PlayerState.Ready)?.copy(subtitles = subtitles) ?: it }
    }

    private fun report(report: PlaybackReport) = reporter.report(sourceId, report)
}
