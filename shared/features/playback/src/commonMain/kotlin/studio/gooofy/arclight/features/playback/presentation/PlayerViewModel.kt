package studio.gooofy.arclight.features.playback.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.common.PlaybackMilestones
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.Chapter
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.TranscodeRequest
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.player.PlaybackStream
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.SubtitleDelivery
import studio.gooofy.arclight.core.player.TrackSelection
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.domain.prefersHdr10
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings
import studio.gooofy.arclight.features.playback.domain.PlaybackReporter
import studio.gooofy.arclight.features.playback.domain.PlaybackRepository
import studio.gooofy.arclight.features.playback.domain.ProgressTracker
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
import studio.gooofy.arclight.features.playback.domain.SyncOffsets
import studio.gooofy.arclight.features.playback.domain.SyncTarget
import studio.gooofy.arclight.features.playback.domain.Trickplay
import studio.gooofy.arclight.features.playback.domain.conversion
import studio.gooofy.arclight.features.playback.domain.subtitles.SubtitleParser
import kotlin.uuid.Uuid

sealed interface PlayerState {
    data object Preparing : PlayerState
    data class Ready(
        val plan: PlaybackPlan,
        val stream: PlaybackStream,
        val subtitles: SubtitleState = SubtitleState(),
        val prompt: PlayerPrompt? = null,
        val trickplay: Trickplay? = null,
        val subtitleStyle: SubtitleStyle = SubtitleStyle(),
        val sync: SyncOffsets = SyncOffsets(),
        val controls: PlayerControlSettings = PlayerControlSettings(),
        val downloadsWholeVideo: Boolean = true,
        val isAwayFromServer: Boolean = false,
        val previousItem: MediaItem? = null,
        val nextItem: MediaItem? = null,
    ) : PlayerState {
        val chapters: List<Chapter> get() = plan.item.details.chapters

        val networkLabel: String get() = if (isAwayFromServer) "Away from your server" else "On your server's network"


        val imageSubtitleStreamIndex: Int?
            get() = subtitles.streamIndex.takeIf { !stream.isTranscoded && plan.subtitleTrack(it)?.isImage == true }

        fun subtitleCuesAt(playbackSeconds: Double): List<SubtitleCue> = subtitles.cuesAt(sync.subtitleTime(playbackSeconds))

        fun chapterIndexAt(seconds: Double): Int = chapters.indexOfLast { it.startSeconds <= seconds }.coerceAtLeast(0)
    }
    data class AwayFromServer(val ready: Ready) : PlayerState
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
    data object Skip : PlayerAction
    data object PlayNext : PlayerAction
    data object DismissUpNext : PlayerAction
    data object Interacted : PlayerAction
    data object PlayPreviousItem : PlayerAction
    data object PlayNextItem : PlayerAction
    data class UpdateControls(val controls: PlayerControlSettings) : PlayerAction
    data class AdjustSync(val target: SyncTarget, val steps: Int) : PlayerAction
    data class ResetSync(val target: SyncTarget) : PlayerAction
    data class PlayAwayFromServer(val remindsAgain: Boolean) : PlayerAction
}

class PlayerViewModel(
    private val sourceId: SourceId,
    private var itemId: ItemId,
    private val start: PlaybackStart,
    private val capabilities: DeviceCapabilities,
    private val isOnMobileData: Boolean,
    private val repository: PlaybackRepository,
    private val planner: PlaybackPlanner,
    private val reporter: PlaybackReporter,
    private val preferences: PlaybackPreferences,
    pro: ProAccess,
    private val milestones: PlaybackMilestones = PlaybackMilestones.None,
) : ViewModel() {
    private val _state = MutableStateFlow<PlayerState>(PlayerState.Preparing)
    private val _commands = MutableSharedFlow<PlayerCommand>(extraBufferCapacity = COMMAND_BUFFER)
    private val prompts = PlayerPrompts(viewModelScope, preferences, pro, ::showPrompt, { _commands.tryEmit(it) }, ::playItem)
    private var neighboursLoad: Job? = null
    private var trickplayLoad: Job? = null
    private var playSessionId = newPlaySessionId()
    private var tracker: ProgressTracker? = null
    private var positionSeconds = 0.0
    private var subtitleLoad: Job? = null
    private var streamSwitch: Job? = null
    private var isMarkedWatched = false
    private var hasStartedPlaying = false

    val state: StateFlow<PlayerState> = _state.asStateFlow()
    val commands: SharedFlow<PlayerCommand> = _commands.asSharedFlow()

    init {
        viewModelScope.launch {
            show(prepare())
        }
    }

    fun onAction(action: PlayerAction) {
        when (action) {
            is PlayerAction.Progressed -> progressed(action.positionSeconds, action.isPlaying)
            is PlayerAction.SelectSubtitle -> selectSubtitle(action.streamIndex)
            is PlayerAction.SelectQuality -> selectQuality(action.quality)
            is PlayerAction.SelectAudio -> selectAudio(action.streamIndex)
            is PlayerAction.SelectVersion -> selectVersion(action.versionId)
            PlayerAction.Skip -> prompts.skip()
            PlayerAction.PlayNext -> prompts.playNow()
            PlayerAction.DismissUpNext -> prompts.dismissUpNext()
            PlayerAction.Interacted -> prompts.interacted()
            PlayerAction.PlayPreviousItem -> (_state.value as? PlayerState.Ready)?.previousItem?.let(::playItem)
            PlayerAction.PlayNextItem -> (_state.value as? PlayerState.Ready)?.nextItem?.let(::playItem)
            is PlayerAction.UpdateControls -> updateControls(action.controls)
            is PlayerAction.AdjustSync -> updateSync { it.adjusted(action.target, action.steps) }
            is PlayerAction.ResetSync -> updateSync { it.reset(action.target) }
            is PlayerAction.PlayAwayFromServer -> playAwayFromServer(action.remindsAgain)
        }
    }

    override fun onCleared() = finishItem()

    private fun finishItem() {
        tracker?.stop()?.let(::report)
        if (isMarkedWatched) reporter.markPlayed(sourceId, itemId)
    }

    private suspend fun prepare(): PlayerState = try {
        val item = repository.item(sourceId, itemId)
        val version = startVersion(item) ?: throw AppException(AppError.Unexpected("No playable version"))
        positionSeconds = if (start.fromBeginning || start.isExtra) 0.0 else item.userData.positionSeconds
        ready(item, version, start.selection?.takeIf { it.versionId == version.id })
    } catch (e: AppException) {
        PlayerState.Failed(e.error)
    }

    private fun startVersion(item: MediaItem): MediaVersion? =
        item.versions.firstOrNull { it.id == start.selection?.versionId } ?: planner.bestVersion(item, capabilities)

    private suspend fun ready(item: MediaItem, version: MediaVersion, selection: TrackSelection? = null): PlayerState.Ready {
        tracker = ProgressTracker(item.id, version.id, playSessionId)
        val subtitleEndpoints = repository.subtitleEndpoints(sourceId, item, version)
        val planned = planner.plan(
            item,
            version,
            subtitleEndpoints,
            capabilities,
            preferences.audioLanguage.value.effective,
            prefersHdr10 = preferences.prefersHdr10(sourceId, item.id),
        )
        val plan = selection?.let { planned.copy(audioStreamIndex = it.audioStreamIndex, subtitleStreamIndex = it.subtitleStreamIndex) } ?: planned
        val stream = stream(plan, plan.qualities.first(), positionSeconds, plan.audioStreamIndex, plan.subtitleStreamIndex)
        val sync = (_state.value as? PlayerState.Ready)?.sync?.forNewFile() ?: SyncOffsets()
        val isAway = isAwayFromServer()
        return PlayerState.Ready(
            plan,
            stream,
            subtitleStyle = preferences.subtitleStyle.value,
            sync = sync,
            controls = preferences.controls.value,
            downloadsWholeVideo = preferences.downloadsWholeVideo.value && !isAway,
            isAwayFromServer = isAway,
        )
    }

    private suspend fun isAwayFromServer(): Boolean = try {
        isOnMobileData || repository.isOnServerNetwork(sourceId) == false
    } catch (e: AppException) {
        false
    }

    private fun show(state: PlayerState) {
        val warns = state is PlayerState.Ready && state.isAwayFromServer && preferences.warnsAwayFromServer.value
        _state.value = if (warns) PlayerState.AwayFromServer(state as PlayerState.Ready) else state
        startItem()
    }

    private fun playAwayFromServer(remindsAgain: Boolean) {
        val warning = _state.value as? PlayerState.AwayFromServer ?: return
        if (!remindsAgain) preferences.setWarnsAwayFromServer(false)
        _state.value = warning.ready
        startItem()
    }

    private fun startItem() {
        val ready = _state.value as? PlayerState.Ready ?: return
        selectSubtitle(ready.plan.subtitleStreamIndex)
        prompts.startItem()
        loadNeighbours(ready.plan.item)
        loadTrickplay(ready.plan)
    }

    private fun loadNeighbours(item: MediaItem) {
        neighboursLoad?.cancel()
        neighboursLoad = viewModelScope.launch {
            val next = loadNextItem(item)
            prompts.nextItem = next
            val previous = loadPreviousItem(item)
            _state.update { ready -> (ready as? PlayerState.Ready)?.takeIf { it.plan.item.id == item.id }?.copy(previousItem = previous, nextItem = next) ?: ready }
        }
    }

    private fun loadTrickplay(plan: PlaybackPlan) {
        trickplayLoad?.cancel()
        trickplayLoad = viewModelScope.launch {
            val trickplay = try {
                repository.trickplay(sourceId, plan.item, plan.version)
            } catch (e: AppException) {
                null
            }
            _state.update { ready -> (ready as? PlayerState.Ready)?.takeIf { it.plan.version == plan.version }?.copy(trickplay = trickplay) ?: ready }
        }
    }

    private suspend fun loadNextItem(item: MediaItem): MediaItem? = try {
        val playlistId = start.playlistId
        when {
            playlistId != null -> repository.playlistItems(sourceId, playlistId).playableAfter(item.id)
            item.type == MediaItemType.Episode -> repository.nextEpisode(sourceId, item)
            else -> null
        }
    } catch (e: AppException) {
        null
    }

    private suspend fun loadPreviousItem(item: MediaItem): MediaItem? = try {
        val playlistId = start.playlistId
        when {
            playlistId != null -> repository.playlistItems(sourceId, playlistId).asReversed().playableAfter(item.id)
            item.type == MediaItemType.Episode -> repository.previousEpisode(sourceId, item)
            else -> null
        }
    } catch (e: AppException) {
        null
    }

    private fun updateControls(controls: PlayerControlSettings) {
        preferences.setControls(controls)
        _state.update { (it as? PlayerState.Ready)?.copy(controls = controls) ?: it }
    }

    private fun playItem(next: MediaItem) {
        val ready = _state.value as? PlayerState.Ready ?: return
        streamSwitch?.cancel()
        streamSwitch = viewModelScope.launch {
            try {
                if (ready.stream.isTranscoded) repository.stopTranscode(sourceId, playSessionId)
                finishItem()
                val item = repository.item(sourceId, next.id)
                val version = planner.bestVersion(item, capabilities) ?: return@launch
                itemId = item.id
                isMarkedWatched = false
                playSessionId = newPlaySessionId()
                positionSeconds = item.userData.positionSeconds.takeUnless { item.userData.played } ?: 0.0
                show(ready(item, version))
            } catch (e: AppException) {
                return@launch
            }
        }
    }

    private fun progressed(positionSeconds: Double, isPlaying: Boolean) {
        this.positionSeconds = positionSeconds
        if (isPlaying) noteStartedPlaying()
        tracker?.update(positionSeconds, isPlaying)?.let(::report)
        markWatchedAtThreshold(positionSeconds)
        (_state.value as? PlayerState.Ready)?.let { prompts.progressed(it.plan.item, positionSeconds, isPlaying) }
    }

    private fun noteStartedPlaying() {
        if (hasStartedPlaying) return
        hasStartedPlaying = true
        milestones.playbackStarted()
    }

    private fun showPrompt(prompt: PlayerPrompt?) {
        _state.update { (it as? PlayerState.Ready)?.copy(prompt = prompt) ?: it }
    }

    private fun updateSync(change: (SyncOffsets) -> SyncOffsets) {
        _state.update { (it as? PlayerState.Ready)?.let { ready -> ready.copy(sync = change(ready.sync)) } ?: it }
    }

    private fun markWatchedAtThreshold(positionSeconds: Double) {
        val item = (_state.value as? PlayerState.Ready)?.plan?.item ?: return
        if (start.isExtra || isMarkedWatched || !preferences.watchedThreshold.value.isReached(item, positionSeconds)) return
        isMarkedWatched = true
        reporter.markPlayed(sourceId, itemId)
    }

    private fun selectQuality(quality: QualityOption) {
        val ready = _state.value as? PlayerState.Ready ?: return
        if (quality != ready.stream.quality) switchStream(ready, quality, ready.stream.audioStreamIndex, ready.subtitles.streamIndex)
    }

    private fun selectAudio(streamIndex: Int) {
        val ready = _state.value as? PlayerState.Ready ?: return
        when {
            streamIndex == ready.stream.audioStreamIndex -> Unit
            ready.stream.isTranscoded -> switchStream(ready, ready.stream.quality, streamIndex, ready.subtitles.streamIndex)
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
                _state.value = ready(ready.plan.item, version).copy(prompt = ready.prompt, previousItem = ready.previousItem, nextItem = ready.nextItem)
                val switched = _state.value as PlayerState.Ready
                selectSubtitle(switched.plan.subtitleStreamIndex)
                loadTrickplay(switched.plan)
            } catch (e: AppException) {
                return@launch
            }
        }
    }

    private fun switchStream(ready: PlayerState.Ready, quality: QualityOption, audioStreamIndex: Int?, subtitleStreamIndex: Int?) {
        streamSwitch?.cancel()
        streamSwitch = viewModelScope.launch {
            try {
                if (ready.stream.isTranscoded) repository.stopTranscode(sourceId, playSessionId)
                startNewPlaySession()
                val stream = stream(ready.plan, quality, positionSeconds, audioStreamIndex, subtitleStreamIndex)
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

    private suspend fun stream(
        plan: PlaybackPlan,
        quality: QualityOption,
        startSeconds: Double,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
    ): PlaybackStream {
        val burnedSubtitleIndex = burnedSubtitleIndex(plan, quality, subtitleStreamIndex)
        val endpoint = if (quality.isOriginal) {
            repository.streamEndpoint(sourceId, plan.item, plan.version)
        } else {
            val request = TranscodeRequest(playSessionId, conversion(plan, quality, audioStreamIndex, burnedSubtitleIndex), audioStreamIndex, burnedSubtitleIndex)
            repository.transcodeEndpoint(sourceId, plan.item, plan.version, request)
        }
        tracker?.isTranscoded = !quality.isOriginal
        return PlaybackStream(endpoint, quality, startSeconds, audioStreamIndex, burnedSubtitleIndex)
    }

    private fun burnedSubtitleIndex(plan: PlaybackPlan, quality: QualityOption, subtitleStreamIndex: Int?): Int? =
        subtitleStreamIndex.takeIf { !quality.isOriginal && plan.subtitleTrack(it)?.isImage == true }

    private fun selectSubtitle(streamIndex: Int?) {
        val ready = _state.value as? PlayerState.Ready ?: return
        subtitleLoad?.cancel()
        updateSubtitles(SubtitleState(streamIndex))
        if (burnedSubtitleIndex(ready.plan, ready.stream.quality, streamIndex) != ready.stream.burnedSubtitleIndex) {
            switchStream(ready, ready.stream.quality, ready.stream.audioStreamIndex, streamIndex)
        }
        val delivery = ready.plan.subtitleTrack(streamIndex)?.delivery as? SubtitleDelivery.Text ?: return
        subtitleLoad = viewModelScope.launch { updateSubtitles(SubtitleState(streamIndex, loadCues(delivery))) }
    }

    private suspend fun loadCues(delivery: SubtitleDelivery.Text): List<SubtitleCue> = try {
        SubtitleParser.parse(repository.subtitles(sourceId, delivery.endpoint), delivery.format)
    } catch (e: AppException) {
        emptyList()
    }

    private fun updateSubtitles(subtitles: SubtitleState) {
        _state.update { (it as? PlayerState.Ready)?.copy(subtitles = subtitles) ?: it }
    }

    private fun report(report: PlaybackReport) {
        if (!start.isExtra) reporter.report(sourceId, report)
    }
}

private fun newPlaySessionId(): String = Uuid.random().toString()

private fun List<MediaItem>.playableAfter(id: ItemId): MediaItem? =
    dropWhile { it.id != id }.drop(1).firstOrNull { it.isPlayable }

private const val COMMAND_BUFFER = 4
