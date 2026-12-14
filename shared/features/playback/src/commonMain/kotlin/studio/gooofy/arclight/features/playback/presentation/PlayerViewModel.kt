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
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.TranscodeRequest
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.player.PlaybackStream
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.SubtitleTrack
import studio.gooofy.arclight.core.player.TrackSelection
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.PlaybackReporter
import studio.gooofy.arclight.features.playback.domain.PlaybackRepository
import studio.gooofy.arclight.features.playback.domain.ProgressTracker
import studio.gooofy.arclight.features.playback.domain.subtitles.SubtitleParser
import kotlin.uuid.Uuid

sealed interface PlayerState {
    data object Preparing : PlayerState
    data class Ready(
        val plan: PlaybackPlan,
        val stream: PlaybackStream,
        val subtitles: SubtitleState = SubtitleState(),
    ) : PlayerState
    data class Failed(val error: AppError) : PlayerState
}

data class SubtitleState(val streamIndex: Int? = null, val cues: List<SubtitleCue> = emptyList()) {
    fun cuesAt(seconds: Double): List<SubtitleCue> = cues.filter { seconds >= it.startSeconds && seconds < it.endSeconds }

    fun textAt(seconds: Double): String? = cuesAt(seconds).joinToString("\n") { it.text }.ifEmpty { null }
}

sealed interface PlayerAction {
    data class Progressed(val positionSeconds: Double, val isPlaying: Boolean) : PlayerAction
    data class SelectSubtitle(val streamIndex: Int?) : PlayerAction
    data class SelectQuality(val quality: QualityOption) : PlayerAction
    data class SelectAudio(val streamIndex: Int) : PlayerAction
    data class SelectVersion(val versionId: VersionId) : PlayerAction
}

class PlayerViewModel(
    private val sourceId: SourceId,
    private val itemId: ItemId,
    private val start: PlaybackStart,
    private val capabilities: DeviceCapabilities,
    private val repository: PlaybackRepository,
    private val planner: PlaybackPlanner,
    private val reporter: PlaybackReporter,
    private val preferences: PlaybackPreferences,
) : ViewModel() {
    private val _state = MutableStateFlow<PlayerState>(PlayerState.Preparing)
    private var playSessionId = newPlaySessionId()
    private var tracker: ProgressTracker? = null
    private var positionSeconds = 0.0
    private var subtitleLoad: Job? = null
    private var streamSwitch: Job? = null
    private var isMarkedWatched = false

    val state: StateFlow<PlayerState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.value = prepare()
            (_state.value as? PlayerState.Ready)?.plan?.subtitleStreamIndex?.let(::selectSubtitle)
        }
    }

    fun onAction(action: PlayerAction) {
        when (action) {
            is PlayerAction.Progressed -> progressed(action.positionSeconds, action.isPlaying)
            is PlayerAction.SelectSubtitle -> selectSubtitle(action.streamIndex)
            is PlayerAction.SelectQuality -> selectQuality(action.quality)
            is PlayerAction.SelectAudio -> selectAudio(action.streamIndex)
            is PlayerAction.SelectVersion -> selectVersion(action.versionId)
        }
    }

    override fun onCleared() {
        tracker?.stop()?.let(::report)
        if (isMarkedWatched) reporter.markPlayed(sourceId, itemId)
    }

    private suspend fun prepare(): PlayerState = try {
        val item = repository.item(sourceId, itemId)
        val version = startVersion(item) ?: throw AppException(AppError.Unexpected("No playable version"))
        positionSeconds = if (start.fromBeginning) 0.0 else item.userData.positionSeconds
        ready(item, version, start.selection?.takeIf { it.versionId == version.id })
    } catch (e: AppException) {
        PlayerState.Failed(e.error)
    }

    private fun startVersion(item: MediaItem): MediaVersion? =
        item.versions.firstOrNull { it.id == start.selection?.versionId } ?: planner.bestVersion(item, capabilities)

    private suspend fun ready(item: MediaItem, version: MediaVersion, selection: TrackSelection? = null): PlayerState.Ready {
        tracker = ProgressTracker(item.id, version.id, playSessionId)
        val subtitleEndpoints = repository.subtitleEndpoints(sourceId, item, version)
        val planned = planner.plan(item, version, subtitleEndpoints, capabilities, preferences.audioLanguage.value.effective)
        val plan = selection?.let { planned.copy(audioStreamIndex = it.audioStreamIndex, subtitleStreamIndex = it.subtitleStreamIndex) } ?: planned
        return PlayerState.Ready(plan, stream(plan, plan.qualities.first(), positionSeconds, plan.audioStreamIndex))
    }

    private fun progressed(positionSeconds: Double, isPlaying: Boolean) {
        this.positionSeconds = positionSeconds
        tracker?.update(positionSeconds, isPlaying)?.let(::report)
        markWatchedAtThreshold(positionSeconds)
    }

    private fun markWatchedAtThreshold(positionSeconds: Double) {
        val item = (_state.value as? PlayerState.Ready)?.plan?.item ?: return
        if (isMarkedWatched || !preferences.watchedThreshold.value.isReached(item, positionSeconds)) return
        isMarkedWatched = true
        reporter.markPlayed(sourceId, itemId)
    }

    private fun selectQuality(quality: QualityOption) {
        val ready = _state.value as? PlayerState.Ready ?: return
        if (quality != ready.stream.quality) switchStream(ready, quality, ready.stream.audioStreamIndex)
    }

    private fun selectAudio(streamIndex: Int) {
        val ready = _state.value as? PlayerState.Ready ?: return
        when {
            streamIndex == ready.stream.audioStreamIndex -> Unit
            ready.stream.isTranscoded -> switchStream(ready, ready.stream.quality, streamIndex)
            else -> _state.value = ready.copy(stream = ready.stream.copy(audioStreamIndex = streamIndex))
        }
    }

    private fun selectVersion(versionId: VersionId) {
        val ready = _state.value as? PlayerState.Ready ?: return
        val version = ready.plan.item.versions.firstOrNull { it.id == versionId } ?: return
        if (version == ready.plan.version) return
        streamSwitch?.cancel()
        streamSwitch = viewModelScope.launch {
            try {
                if (ready.stream.isTranscoded) repository.stopTranscode(sourceId, playSessionId)
                tracker?.stop()?.let(::report)
                playSessionId = newPlaySessionId()
                val switched = ready(ready.plan.item, version)
                _state.value = switched
                selectSubtitle(switched.plan.subtitleStreamIndex)
            } catch (e: AppException) {
                return@launch
            }
        }
    }

    private fun switchStream(ready: PlayerState.Ready, quality: QualityOption, audioStreamIndex: Int?) {
        streamSwitch?.cancel()
        streamSwitch = viewModelScope.launch {
            try {
                if (ready.stream.isTranscoded) repository.stopTranscode(sourceId, playSessionId)
                startNewPlaySession()
                val stream = stream(ready.plan, quality, positionSeconds, audioStreamIndex)
                _state.update { (it as? PlayerState.Ready)?.copy(stream = stream) ?: it }
            } catch (e: AppException) {
                return@launch
            }
        }
    }

    private fun startNewPlaySession() {
        playSessionId = newPlaySessionId()
        tracker?.switchSession(playSessionId)?.let(::report)
    }

    private suspend fun stream(plan: PlaybackPlan, quality: QualityOption, startSeconds: Double, audioStreamIndex: Int?): PlaybackStream {
        val endpoint = if (quality.isOriginal) {
            repository.streamEndpoint(sourceId, plan.item, plan.version)
        } else {
            val request = TranscodeRequest(playSessionId, quality.maxBitrate!!, quality.maxHeight, audioStreamIndex)
            repository.transcodeEndpoint(sourceId, plan.item, plan.version, request)
        }
        tracker?.isTranscoded = !quality.isOriginal
        return PlaybackStream(endpoint, quality, startSeconds, audioStreamIndex)
    }

    private fun selectSubtitle(streamIndex: Int?) {
        val ready = _state.value as? PlayerState.Ready ?: return
        subtitleLoad?.cancel()
        updateSubtitles(SubtitleState(streamIndex))
        val track = ready.plan.subtitleTracks.firstOrNull { it.streamIndex == streamIndex } ?: return
        subtitleLoad = viewModelScope.launch { updateSubtitles(SubtitleState(streamIndex, loadCues(track))) }
    }

    private suspend fun loadCues(track: SubtitleTrack): List<SubtitleCue> = try {
        SubtitleParser.parse(repository.subtitles(sourceId, track.endpoint), track.format)
    } catch (e: AppException) {
        emptyList()
    }

    private fun updateSubtitles(subtitles: SubtitleState) {
        _state.update { (it as? PlayerState.Ready)?.copy(subtitles = subtitles) ?: it }
    }

    private fun report(report: PlaybackReport) = reporter.report(sourceId, report)
}

private fun newPlaySessionId(): String = Uuid.random().toString()
