package studio.gooofy.arclight.features.playback.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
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
import studio.gooofy.arclight.core.model.allCopies
import studio.gooofy.arclight.core.model.withCopies
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.TitleCopyFinder
import studio.gooofy.arclight.core.player.WatchHistory
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.player.PlaybackStream
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.SubtitleDelivery
import studio.gooofy.arclight.core.player.TrackSelection
import studio.gooofy.arclight.core.player.VersionOption
import studio.gooofy.arclight.features.cast.domain.CastAccount
import studio.gooofy.arclight.features.cast.domain.CastIdentity
import studio.gooofy.arclight.features.cast.domain.CastInvitation
import studio.gooofy.arclight.features.cast.domain.CastMessage
import studio.gooofy.arclight.features.cast.domain.CastRemote
import studio.gooofy.arclight.features.cast.domain.DeviceCasting
import studio.gooofy.arclight.features.cast.domain.NearbyDevice
import studio.gooofy.arclight.features.playback.domain.CastReceiver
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
import studio.gooofy.arclight.features.playback.domain.BufferSize
import studio.gooofy.arclight.features.playback.domain.castQuality
import studio.gooofy.arclight.features.playback.domain.forReceiver
import studio.gooofy.arclight.features.playback.domain.conversion
import studio.gooofy.arclight.features.playback.domain.subtitles.SubtitleParser
import studio.gooofy.arclight.features.playback.domain.rememberSubtitle
import studio.gooofy.arclight.features.playback.domain.subtitleRules
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

sealed interface PlayerState {
    data object Preparing : PlayerState
    data class Ready(
        val plan: PlaybackPlan,
        val stream: PlaybackStream,
        val subtitles: SubtitleState = SubtitleState(),
        val lastSubtitleStreamIndex: Int? = null,
        val prompt: PlayerPrompt? = null,
        val trickplay: Trickplay? = null,
        val subtitleStyle: SubtitleStyle = SubtitleStyle(),
        val sync: SyncOffsets = SyncOffsets(),
        val controls: PlayerControlSettings = PlayerControlSettings(),
        val bufferSize: BufferSize = BufferSize.Default,
        val isAwayFromServer: Boolean = false,
        val previousItem: MediaItem? = null,
        val nextItem: MediaItem? = null,
        val castingTo: String? = null,
        val device: DevicePlayback? = null,
        val castNotice: String? = null,
        val castInvitation: CastInvitation? = null,
        val accountChoice: CastAccountChoice? = null,
        val canCast: Boolean = true,
    ) : PlayerState {
        val chapters: List<Chapter> get() = plan.item.details.chapters

        val networkLabel: String get() = if (isAwayFromServer) "Away from your server" else "On your server's network"

        val castingLabel: String? get() = castingTo?.let { "Playing on $it" }

        val allowsSubtitles: Boolean get() = castingTo == null || device != null

        val subtitleToggle: SubtitleToggle?
            get() {
                if (!allowsSubtitles) return null
                val track = plan.subtitleTrack(lastSubtitleStreamIndex) ?: plan.subtitleTracks.firstOrNull()
                return when {
                    track == null -> SubtitleToggle(null, "No subtitles")
                    subtitles.streamIndex != null -> SubtitleToggle(null, "Subtitles off")
                    else -> SubtitleToggle(track.streamIndex, "Subtitles: ${track.label}")
                }
            }

        val imageSubtitleStreamIndex: Int?
            get() = subtitles.streamIndex.takeIf { !stream.isTranscoded && plan.subtitleTrack(it)?.isImage == true }

        fun subtitleCuesAt(playbackSeconds: Double): List<SubtitleCue> = subtitles.cuesAt(sync.subtitleTime(playbackSeconds))

        fun chapterIndexAt(seconds: Double): Int = chapters.indexOfLast { it.startSeconds <= seconds }.coerceAtLeast(0)
    }
    data class AwayFromServer(val ready: Ready) : PlayerState
    data class Failed(val error: AppError) : PlayerState
}

data class CastAccountChoice(val deviceName: String, val signedInAs: String, val userName: String)

data class DevicePlayback(val positionSeconds: Double, val durationSeconds: Double, val isPlaying: Boolean, val volume: Double? = null)

sealed interface DeviceControl {
    data object Play : DeviceControl
    data object Pause : DeviceControl
    data class Seek(val seconds: Double) : DeviceControl
    data class SetVolume(val level: Double) : DeviceControl
}

data class SubtitleToggle(val streamIndex: Int?, val label: String)

data class SubtitleState(val streamIndex: Int? = null, val cues: List<SubtitleCue> = emptyList()) {
    fun cuesAt(seconds: Double): List<SubtitleCue> = cues.filter { seconds >= it.startSeconds && seconds < it.endSeconds }

    fun textAt(seconds: Double): String? = cuesAt(seconds).joinToString("\n") { it.text }.ifEmpty { null }
}

sealed interface PlayerAction {
    data class Progressed(val positionSeconds: Double, val isPlaying: Boolean, val volume: Double? = null) : PlayerAction
    data class SelectSubtitle(val streamIndex: Int?) : PlayerAction
    data class SelectQuality(val quality: QualityOption) : PlayerAction
    data class SelectAudio(val streamIndex: Int) : PlayerAction
    data class SelectVersion(val version: VersionOption) : PlayerAction
    data object Skip : PlayerAction
    data object PlayNext : PlayerAction
    data object DismissUpNext : PlayerAction
    data object AcceptPrompt : PlayerAction
    data object Interacted : PlayerAction
    data object PlayPreviousItem : PlayerAction
    data object PlayNextItem : PlayerAction
    data class UpdateControls(val controls: PlayerControlSettings) : PlayerAction
    data class UpdateSubtitleStyle(val style: SubtitleStyle) : PlayerAction
    data class AdjustSync(val target: SyncTarget, val steps: Int) : PlayerAction
    data class ResetSync(val target: SyncTarget) : PlayerAction
    data class PlayAwayFromServer(val remindsAgain: Boolean) : PlayerAction
    data class CastTo(val receiver: CastReceiver?) : PlayerAction
    data class CastToDevice(val device: NearbyDevice?) : PlayerAction
    data class ControlDevice(val control: DeviceControl) : PlayerAction
    data class AnswerCast(val accepts: Boolean) : PlayerAction
    data class ChooseCastAccount(val account: CastAccount?) : PlayerAction
}

class PlayerViewModel(
    private var sourceId: SourceId,
    private var itemId: ItemId,
    private val start: PlaybackStart,
    private val capabilities: DeviceCapabilities,
    private val isOnMobileData: Boolean,
    private val repository: PlaybackRepository,
    private val planner: PlaybackPlanner,
    private val reporter: PlaybackReporter,
    private val preferences: PlaybackPreferences,
    private val casting: DeviceCasting = DeviceCasting.None,
    private val remote: CastRemote = CastRemote.None,
    private val copyFinder: TitleCopyFinder = TitleCopyFinder.None,
    private val history: WatchHistory = WatchHistory.None,
) : ViewModel() {
    private val _state = MutableStateFlow<PlayerState>(PlayerState.Preparing)
    private val _commands = MutableSharedFlow<PlayerCommand>(extraBufferCapacity = COMMAND_BUFFER)
    private val prompts = PlayerPrompts(viewModelScope, preferences, ::showPrompt, { _commands.tryEmit(it) }, ::playItem)
    private var neighboursLoad: Job? = null
    private var trickplayLoad: Job? = null
    private var networkCheck: Job? = null
    private var playSessionId = newPlaySessionId()
    private var tracker: ProgressTracker? = null
    private var positionSeconds = 0.0
    private var subtitleLoad: Job? = null
    private var streamSwitch: Job? = null
    private var isMarkedWatched = false
    private var receiver: CastReceiver? = null
    private val deviceLink = DeviceCastLink(viewModelScope, casting, ::deviceMessage, ::deviceLost)
    private var awaitedItemId: String? = null
    private var volumeHold: Job? = null
    private var subtitlesBeforeCasting: Int? = null
    private var isPlaying = false
    private var resumesAfterInvitation = false
    private var castAccount = CastAccount.Match
    private var lastPlay: CastMessage.Play? = null
    private var copies: List<MediaItem> = emptyList()

    val state: StateFlow<PlayerState> = _state.asStateFlow()
    val commands: SharedFlow<PlayerCommand> = _commands.asSharedFlow()

    init {
        viewModelScope.launch {
            show(prepare())
        }
        if (start.isCast) followSender()
        viewModelScope.launch { remote.invitation.collect(::invited) }
    }

    fun onAction(action: PlayerAction) {
        when (action) {
            is PlayerAction.Progressed -> progressed(action.positionSeconds, action.isPlaying, action.volume)
            is PlayerAction.SelectSubtitle -> chooseSubtitle(action.streamIndex)
            is PlayerAction.SelectQuality -> selectQuality(action.quality)
            is PlayerAction.SelectAudio -> selectAudio(action.streamIndex)
            is PlayerAction.SelectVersion -> selectVersion(action.version)
            PlayerAction.Skip -> prompts.skip()
            PlayerAction.PlayNext -> prompts.playNow()
            PlayerAction.DismissUpNext -> prompts.dismissUpNext()
            PlayerAction.AcceptPrompt -> prompts.accept()
            PlayerAction.Interacted -> prompts.interacted()
            PlayerAction.PlayPreviousItem -> (_state.value as? PlayerState.Ready)?.previousItem?.let(::playItem)
            PlayerAction.PlayNextItem -> (_state.value as? PlayerState.Ready)?.nextItem?.let(::playItem)
            is PlayerAction.UpdateControls -> updateControls(action.controls)
            is PlayerAction.UpdateSubtitleStyle -> updateSubtitleStyle(action.style)
            is PlayerAction.AdjustSync -> updateSync { it.adjusted(action.target, action.steps) }
            is PlayerAction.ResetSync -> updateSync { it.reset(action.target) }
            is PlayerAction.PlayAwayFromServer -> playAwayFromServer(action.remindsAgain)
            is PlayerAction.CastTo -> castTo(action.receiver)
            is PlayerAction.CastToDevice -> castToDevice(action.device)
            is PlayerAction.ControlDevice -> controlDevice(action.control)
            is PlayerAction.AnswerCast -> answerCast(action.accepts)
            is PlayerAction.ChooseCastAccount -> chooseCastAccount(action.account)
        }
    }

    override fun onCleared() {
        finishItem()
        deviceLink.stop(stopsReceiver = false)
        if (start.isCast) remote.report(CastMessage.Stopped(itemId.value))
    }

    private fun finishItem() {
        tracker?.stop()?.let(::report)
        if (isMarkedWatched) reporter.markPlayed(sourceId, itemId, copies)
    }

    private suspend fun prepare(): PlayerState = try {
        val item = playedCopy(repository.item(sourceId, itemId))
        val version = startVersion(item) ?: throw AppException(AppError.Unexpected("No playable version"))
        positionSeconds = start.positionSeconds ?: if (start.fromBeginning || start.isExtra) 0.0 else item.userData.positionSeconds
        ready(item, version, start.selection?.takeIf { it.versionId == version.id })
    } catch (e: AppException) {
        PlayerState.Failed(e.error)
    }

    private suspend fun playedCopy(requested: MediaItem): MediaItem {
        if (!savesHistory || start.isCast) return requested
        val lookup = viewModelScope.async { copyFinder.copiesOf(requested) }
        val found = withTimeoutOrNull(COPY_WAIT) { lookup.await() }
        if (found == null) viewModelScope.launch { addLateCopies(requested, lookup.await()) }
        val all = requested.withCopies(found.orEmpty()).allCopies
        val chosen = if (copyFinder.picksBestVersion && !start.keepsCopy) bestCopy(all) ?: requested else requested
        copies = all.filterNot { it.sourceId == chosen.sourceId && it.id == chosen.id }
        sourceId = chosen.sourceId
        itemId = chosen.id
        val played = if (chosen.sourceId == requested.sourceId) requested else repository.item(chosen.sourceId, chosen.id)
        return played.withCopies(copies)
    }

    private fun addLateCopies(requested: MediaItem, late: List<MediaItem>) {
        if (itemId == requested.id && sourceId == requested.sourceId) copies = late
    }

    private suspend fun bestCopy(all: List<MediaItem>): MediaItem? {
        if (all.size < 2) return null
        val atHome = if (isOnMobileData || !checksNetworkFirst) emptySet() else withTimeoutOrNull(COPY_WAIT) { all.map { it.sourceId }.distinct().filter { isOnServerNetwork(it) }.toSet() }.orEmpty()
        return planner.bestCopy(all, activeCapabilities) { it.sourceId in atHome }
    }

    private suspend fun isOnServerNetwork(sourceId: SourceId): Boolean = try {
        repository.isOnServerNetwork(sourceId) == true
    } catch (e: AppException) {
        false
    }

    private fun startVersion(item: MediaItem): MediaVersion? =
        item.versions.firstOrNull { it.id == start.selection?.versionId } ?: planner.bestVersion(item, activeCapabilities)

    private val activeCapabilities: DeviceCapabilities get() = receiver?.type?.capabilities ?: capabilities

    private suspend fun ready(item: MediaItem, version: MediaVersion, selection: TrackSelection? = null): PlayerState.Ready {
        tracker = ProgressTracker(item.id, version.id, playSessionId, item.runtimeSeconds)
        val subtitleEndpoints = repository.subtitleEndpoints(sourceId, item, version)
        val planned = planner.plan(
            item,
            version,
            subtitleEndpoints,
            activeCapabilities,
            preferences.audioLanguage.value.effective,
            prefersHdr10 = preferences.prefersHdr10(sourceId, item.id),
            subtitles = preferences.subtitleRules(item),
        ).let { plan -> receiver?.let { plan.forReceiver(it.type) } ?: plan }
        val selected = selection?.let { planned.copy(audioStreamIndex = it.audioStreamIndex, subtitleStreamIndex = it.subtitleStreamIndex) } ?: planned
        val plan = if (receiver == null) selected else selected.copy(subtitleStreamIndex = null)
        val quality = qualityFor(plan, plan.qualities.first(), plan.audioStreamIndex)
        val stream = stream(plan, quality, positionSeconds, plan.audioStreamIndex, plan.subtitleStreamIndex)
        val sync = (_state.value as? PlayerState.Ready)?.sync?.forNewFile() ?: SyncOffsets()
        val isAway = if (checksNetworkFirst) isAwayFromServer() else isOnMobileData
        if (!checksNetworkFirst) checkNetworkWhilePlaying(plan)
        return PlayerState.Ready(
            plan,
            stream,
            subtitleStyle = preferences.subtitleStyle.value,
            sync = sync,
            controls = preferences.controls.value,
            bufferSize = preferences.bufferSize.value.allowedWhen(isAway),
            isAwayFromServer = isAway,
            canCast = !start.isCast,
            castingTo = receiver?.name,
        )
    }

    private val checksNetworkFirst: Boolean get() = preferences.warnsAwayFromServer.value

    private fun checkNetworkWhilePlaying(plan: PlaybackPlan) {
        networkCheck?.cancel()
        networkCheck = viewModelScope.launch {
            val isAway = isAwayFromServer()
            _state.first { (it as? PlayerState.Ready)?.plan === plan }
            _state.update { ready -> (ready as? PlayerState.Ready)?.takeIf { it.plan === plan }?.copy(isAwayFromServer = isAway) ?: ready }
        }
    }

    private suspend fun isAwayFromServer(): Boolean = try {
        isOnMobileData || repository.isOnServerNetwork(sourceId) == false
    } catch (e: AppException) {
        false
    }

    private fun show(state: PlayerState) {
        val warns = state is PlayerState.Ready && state.isAwayFromServer && preferences.warnsAwayFromServer.value && !start.isCast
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

    private fun updateSubtitleStyle(style: SubtitleStyle) {
        preferences.setSubtitleStyle(style)
        _state.update { (it as? PlayerState.Ready)?.copy(subtitleStyle = style) ?: it }
    }

    private fun playItem(next: MediaItem) {
        val ready = _state.value as? PlayerState.Ready ?: return
        if (deviceLink.device != null) return showOnDevice(next.id, sendsPlay = true)
        streamSwitch?.cancel()
        streamSwitch = viewModelScope.launch {
            try {
                if (ready.stream.isTranscoded) repository.stopTranscode(sourceId, playSessionId)
                finishItem()
                val item = playedCopy(repository.item(sourceId, next.id))
                val version = planner.bestVersion(item, activeCapabilities) ?: return@launch
                itemId = item.id
                isMarkedWatched = false
                playSessionId = newPlaySessionId()
                positionSeconds = item.userData.positionSeconds
                show(ready(item, version))
            } catch (e: AppException) {
                return@launch
            }
        }
    }

    private fun progressed(positionSeconds: Double, isPlaying: Boolean, volume: Double?) {
        this.isPlaying = isPlaying
        if (deviceLink.device != null) return
        this.positionSeconds = positionSeconds
        if (start.isCast) reportToSender(isPlaying, volume)
        tracker?.update(positionSeconds, isPlaying)?.let(::report)
        markWatchedAtThreshold(positionSeconds)
        (_state.value as? PlayerState.Ready)?.let { prompts.progressed(it.plan.item, positionSeconds, isPlaying) }
    }

    private fun showPrompt(prompt: PlayerPrompt?) {
        _state.update { (it as? PlayerState.Ready)?.copy(prompt = prompt) ?: it }
    }

    private fun updateSync(change: (SyncOffsets) -> SyncOffsets) {
        _state.update { (it as? PlayerState.Ready)?.let { ready -> ready.copy(sync = change(ready.sync)) } ?: it }
    }

    private fun markWatchedAtThreshold(positionSeconds: Double) {
        val item = (_state.value as? PlayerState.Ready)?.plan?.item ?: return
        if (!savesHistory || isMarkedWatched || !preferences.watchedThreshold.value.isReached(item, positionSeconds)) return
        isMarkedWatched = true
        reporter.markPlayed(sourceId, itemId, copies)
        history.finished(item)
    }

    private fun selectQuality(quality: QualityOption) {
        val ready = _state.value as? PlayerState.Ready ?: return
        if (deviceLink.device != null) return
        if (quality != ready.stream.quality) switchStream(ready, quality, ready.stream.audioStreamIndex, ready.subtitles.streamIndex)
    }

    private fun selectAudio(streamIndex: Int) {
        val ready = _state.value as? PlayerState.Ready ?: return
        if (deviceLink.device != null) {
            _state.value = ready.copy(stream = ready.stream.copy(audioStreamIndex = streamIndex))
            return deviceLink.send(CastMessage.SelectAudio(streamIndex))
        }
        val quality = qualityFor(ready.plan, ready.stream.quality, streamIndex)
        when {
            streamIndex == ready.stream.audioStreamIndex -> Unit
            ready.stream.isTranscoded || quality != ready.stream.quality -> switchStream(ready, quality, streamIndex, ready.subtitles.streamIndex)
            else -> _state.value = ready.copy(stream = ready.stream.copy(audioStreamIndex = streamIndex))
        }
    }

    private fun selectVersion(option: VersionOption) {
        val ready = _state.value as? PlayerState.Ready ?: return
        if (!option.isOn(ready.plan.item)) return switchCopy(ready, option)
        val version = ready.plan.item.versions.firstOrNull { it.id == option.id } ?: return
        if (version == ready.plan.version) return
        if (deviceLink.device != null) showOnDevice(ready.plan.item.id, sendsPlay = true, versionId = version.id) else restart(ready, version)
    }

    private fun switchCopy(ready: PlayerState.Ready, option: VersionOption) {
        if (deviceLink.device != null || start.isCast) return
        restart(ready) { playCopy(ready.plan.item, option) }
    }

    private suspend fun playCopy(current: MediaItem, option: VersionOption): Pair<MediaItem, MediaVersion> {
        val all = current.allCopies
        val chosen = repository.item(option.sourceId, option.itemId)
        copies = all.filterNot { option.isOn(it) }
        sourceId = option.sourceId
        itemId = option.itemId
        val item = chosen.withCopies(copies)
        val version = item.versions.firstOrNull { it.id == option.id } ?: throw AppException(AppError.Unexpected("No playable version"))
        return item to version
    }

    private fun castTo(receiver: CastReceiver?) {
        if (receiver == this.receiver || deviceLink.device != null) return
        this.receiver = receiver
        val ready = _state.value as? PlayerState.Ready ?: return
        val subtitleStreamIndex = if (receiver == null) subtitlesBeforeCasting else null
        if (receiver != null && ready.castingTo == null) subtitlesBeforeCasting = ready.subtitles.streamIndex
        restart(ready, ready.plan.version, TrackSelection(ready.plan.version.id, ready.stream.audioStreamIndex, subtitleStreamIndex))
    }

    private fun castToDevice(device: NearbyDevice?) {
        val ready = _state.value as? PlayerState.Ready ?: return
        if (device == null) return leaveDevice(stopsReceiver = true)
        val identity = casting.identity(sourceId) ?: return
        streamSwitch?.cancel()
        subtitleLoad?.cancel()
        stopLocalStream(ready)
        awaitedItemId = itemId.value
        castAccount = CastAccount.Match
        _state.value = ready.copy(
            castingTo = device.name,
            device = DevicePlayback(positionSeconds, ready.plan.item.runtimeSeconds ?: 0.0, isPlaying = true),
            subtitles = SubtitleState(ready.subtitles.streamIndex),
            castNotice = null,
        )
        deviceLink.start(device, playMessage(identity, ready))
    }

    private fun stopLocalStream(ready: PlayerState.Ready) {
        tracker?.stop()?.let(::report)
        tracker = null
        if (!ready.stream.isTranscoded) return
        viewModelScope.launch {
            try {
                repository.stopTranscode(sourceId, playSessionId)
            } catch (e: AppException) {
                return@launch
            }
        }
    }

    private fun playMessage(identity: CastIdentity, ready: PlayerState.Ready) = CastMessage.Play(
        serverId = identity.serverId,
        itemId = ready.plan.item.id.value,
        versionId = ready.plan.version.id.value,
        positionSeconds = positionSeconds,
        audioStreamIndex = ready.stream.audioStreamIndex,
        subtitleStreamIndex = ready.subtitles.streamIndex,
        playlistId = start.playlistId?.value,
        senderName = casting.deviceName,
        title = ready.plan.item.castTitle,
        userId = identity.userId,
        userName = identity.userName,
        account = castAccount,
    ).also { lastPlay = it }

    private val MediaItem.castTitle: String get() = listOfNotNull(seriesName, title).joinToString(": ")

    private fun askForCastAccount(signedInAs: String) {
        val identity = casting.identity(sourceId) ?: return
        _state.update { (it as? PlayerState.Ready)?.copy(accountChoice = CastAccountChoice(deviceName, signedInAs, identity.userName)) ?: it }
    }

    private fun chooseCastAccount(account: CastAccount?) {
        _state.update { (it as? PlayerState.Ready)?.copy(accountChoice = null) ?: it }
        if (account == null) return leaveDevice()
        castAccount = account
        val play = lastPlay?.copy(account = account) ?: return
        lastPlay = play
        deviceLink.send(play)
    }

    private fun invited(invitation: CastInvitation?) {
        val ready = _state.value as? PlayerState.Ready
        if (ready == null) {
            invitation?.let(remote::accept)
            return
        }
        if (invitation != null && ready.castInvitation == null) {
            resumesAfterInvitation = isPlaying
            _commands.tryEmit(PlayerCommand.Pause)
        }
        if (invitation == null && resumesAfterInvitation) _commands.tryEmit(PlayerCommand.Play)
        _state.value = ready.copy(castInvitation = invitation)
    }

    private fun answerCast(accepts: Boolean) {
        val invitation = (_state.value as? PlayerState.Ready)?.castInvitation ?: return
        if (accepts) {
            resumesAfterInvitation = false
            remote.accept(invitation)
        } else {
            remote.decline(invitation)
        }
    }

    private fun controlDevice(control: DeviceControl) {
        val ready = _state.value as? PlayerState.Ready ?: return
        val playback = ready.device ?: return
        val (message, shown) = when (control) {
            DeviceControl.Play -> CastMessage.Resume to playback.copy(isPlaying = true)
            DeviceControl.Pause -> CastMessage.Pause to playback.copy(isPlaying = false)
            is DeviceControl.Seek -> CastMessage.Seek(control.seconds) to playback.copy(positionSeconds = control.seconds)
            is DeviceControl.SetVolume -> {
                holdVolume()
                CastMessage.SetVolume(control.level) to playback.copy(volume = control.level)
            }
        }
        deviceLink.send(message)
        _state.value = ready.copy(device = shown)
    }

    private fun holdVolume() {
        volumeHold?.cancel()
        volumeHold = viewModelScope.launch { delay(VOLUME_SETTLE) }
    }

    private fun deviceMessage(message: CastMessage) {
        when (message) {
            is CastMessage.Status -> deviceStatus(message)
            is CastMessage.Stopped -> if (awaitedItemId == null && message.itemId == itemId.value) deviceStopped()
            CastMessage.Unavailable -> leaveDevice(notice = "$deviceName isn't signed in to this server")
            CastMessage.Declined -> leaveDevice(notice = "$deviceName declined")
            CastMessage.SignInCancelled -> leaveDevice(notice = "Sign-in on $deviceName was cancelled")
            is CastMessage.AccountDiffers -> askForCastAccount(message.userName)
            else -> Unit
        }
    }

    private fun deviceStatus(status: CastMessage.Status) {
        if (awaitedItemId?.let { it != status.itemId } == true) return
        awaitedItemId = null
        positionSeconds = status.positionSeconds
        if (status.itemId != itemId.value) return showOnDevice(ItemId(status.itemId), sendsPlay = false)
        _state.update { state ->
            (state as? PlayerState.Ready)?.copy(
                device = DevicePlayback(status.positionSeconds, status.durationSeconds, status.isPlaying, if (volumeHold?.isActive == true) state.device?.volume else status.volume),
                subtitles = SubtitleState(status.subtitleStreamIndex),
                stream = state.stream.copy(audioStreamIndex = status.audioStreamIndex),
            ) ?: state
        }
    }

    private fun deviceStopped() {
        deviceLink.stop(stopsReceiver = false)
        _commands.tryEmit(PlayerCommand.Close)
    }

    private fun deviceLost() {
        leaveDevice(notice = "Lost connection to $deviceName")
    }

    private val deviceName: String get() = deviceLink.device?.name ?: "the other device"

    private fun leaveDevice(notice: String? = null, stopsReceiver: Boolean = false) {
        val ready = _state.value as? PlayerState.Ready ?: return
        if (ready.device == null) return
        deviceLink.stop(stopsReceiver)
        awaitedItemId = null
        val selection = TrackSelection(ready.plan.version.id, ready.stream.audioStreamIndex, ready.subtitles.streamIndex)
        restart(ready.copy(castingTo = null, device = null, castNotice = notice), ready.plan.version, selection)
        if (notice != null) clearNoticeLater()
    }

    private fun clearNoticeLater() {
        viewModelScope.launch {
            delay(CAST_NOTICE_DURATION)
            _state.update { (it as? PlayerState.Ready)?.copy(castNotice = null) ?: it }
        }
    }

    private fun showOnDevice(id: ItemId, sendsPlay: Boolean, versionId: VersionId? = null) {
        val device = deviceLink.device ?: return
        val identity = casting.identity(sourceId) ?: return
        if (sendsPlay) awaitedItemId = id.value
        streamSwitch?.cancel()
        streamSwitch = viewModelScope.launch {
            try {
                val current = _state.value as? PlayerState.Ready ?: return@launch
                val isSameItem = id == current.plan.item.id
                val item = if (isSameItem) current.plan.item else repository.item(sourceId, id)
                val version = item.versions.firstOrNull { it.id == versionId } ?: planner.bestVersion(item, capabilities) ?: return@launch
                itemId = item.id
                if (sendsPlay && !isSameItem) positionSeconds = item.userData.positionSeconds
                val shown = ready(item, version).copy(castingTo = device.name, device = DevicePlayback(positionSeconds, item.runtimeSeconds ?: 0.0, isPlaying = true, current.device?.volume))
                tracker = null
                _state.value = shown
                loadNeighbours(item)
                if (sendsPlay) deviceLink.send(playMessage(identity, shown))
            } catch (e: AppException) {
                return@launch
            }
        }
    }

    private fun followSender() {
        viewModelScope.launch { remote.commands.collect(::senderCommand) }
    }

    private fun senderCommand(command: CastMessage) {
        when (command) {
            CastMessage.Resume -> _commands.tryEmit(PlayerCommand.Play)
            CastMessage.Pause -> _commands.tryEmit(PlayerCommand.Pause)
            is CastMessage.Seek -> _commands.tryEmit(PlayerCommand.Seek(command.seconds))
            is CastMessage.SetVolume -> _commands.tryEmit(PlayerCommand.SetVolume(command.level.coerceIn(0.0, 1.0)))
            is CastMessage.SelectAudio -> selectAudio(command.streamIndex)
            is CastMessage.SelectSubtitle -> selectSubtitle(command.streamIndex)
            CastMessage.Stop -> _commands.tryEmit(PlayerCommand.Close)
            else -> Unit
        }
    }

    private fun reportToSender(isPlaying: Boolean, volume: Double?) {
        val ready = _state.value as? PlayerState.Ready ?: return
        val status = CastMessage.Status(
            itemId = itemId.value,
            positionSeconds = positionSeconds,
            durationSeconds = ready.plan.item.runtimeSeconds ?: 0.0,
            isPlaying = isPlaying,
            audioStreamIndex = ready.stream.audioStreamIndex,
            subtitleStreamIndex = ready.subtitles.streamIndex,
            volume = volume,
        )
        remote.report(status)
    }

    private fun restart(ready: PlayerState.Ready, version: MediaVersion, selection: TrackSelection? = null) =
        restart(ready, selection) { ready.plan.item to version }

    private fun restart(ready: PlayerState.Ready, selection: TrackSelection? = null, target: suspend () -> Pair<MediaItem, MediaVersion>) {
        streamSwitch?.cancel()
        streamSwitch = viewModelScope.launch {
            try {
                if (ready.stream.isTranscoded) repository.stopTranscode(sourceId, playSessionId)
                tracker?.stop()?.let(::report)
                playSessionId = newPlaySessionId()
                val (item, version) = target()
                _state.value = ready(item, version, selection)
                    .copy(prompt = ready.prompt, previousItem = ready.previousItem, nextItem = ready.nextItem, castNotice = ready.castNotice)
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
        val conversion = conversion(plan, quality, audioStreamIndex, burnedSubtitleIndex).takeUnless { quality.isOriginal }
        val endpoint = if (conversion == null) {
            repository.streamEndpoint(sourceId, plan.item, plan.version)
        } else {
            repository.transcodeEndpoint(sourceId, plan.item, plan.version, TranscodeRequest(playSessionId, conversion, audioStreamIndex, burnedSubtitleIndex))
        }
        tracker?.isTranscoded = conversion != null
        return PlaybackStream(endpoint, quality, startSeconds, audioStreamIndex, burnedSubtitleIndex, conversion)
    }

    private fun burnedSubtitleIndex(plan: PlaybackPlan, quality: QualityOption, subtitleStreamIndex: Int?): Int? =
        subtitleStreamIndex.takeIf { !quality.isOriginal && plan.subtitleTrack(it)?.isImage == true }

    private fun qualityFor(plan: PlaybackPlan, requested: QualityOption, audioStreamIndex: Int?): QualityOption =
        if (receiver == null) requested else castQuality(plan, requested, audioStreamIndex)

    private fun chooseSubtitle(streamIndex: Int?) {
        val ready = _state.value as? PlayerState.Ready ?: return
        if (ready.allowsSubtitles && !start.isExtra && !start.isCast) preferences.rememberSubtitle(ready.plan.item, ready.plan.version, streamIndex)
        selectSubtitle(streamIndex)
    }

    private fun selectSubtitle(streamIndex: Int?) {
        val ready = _state.value as? PlayerState.Ready ?: return
        if (!ready.allowsSubtitles) return
        subtitleLoad?.cancel()
        updateSubtitles(SubtitleState(streamIndex))
        if (deviceLink.device != null) return deviceLink.send(CastMessage.SelectSubtitle(streamIndex))
        val burnedIndex = burnedSubtitleIndex(ready.plan, ready.stream.quality, streamIndex)
        if (burnedIndex != ready.stream.burnedSubtitleIndex) {
            switchStream(ready, ready.stream.quality, ready.stream.audioStreamIndex, streamIndex)
        }
        if (burnedIndex != null) return
        val delivery = ready.plan.subtitleTrack(streamIndex)?.delivery as? SubtitleDelivery.Text ?: return
        subtitleLoad = viewModelScope.launch { updateSubtitles(SubtitleState(streamIndex, loadCues(delivery))) }
    }

    private suspend fun loadCues(delivery: SubtitleDelivery.Text): List<SubtitleCue> = try {
        SubtitleParser.parse(repository.subtitles(sourceId, delivery.endpoint), delivery.format)
    } catch (e: AppException) {
        emptyList()
    }

    private fun updateSubtitles(subtitles: SubtitleState) {
        _state.update { state ->
            (state as? PlayerState.Ready)?.let {
                it.copy(subtitles = subtitles, lastSubtitleStreamIndex = subtitles.streamIndex ?: it.lastSubtitleStreamIndex)
            } ?: state
        }
    }

    private fun report(report: PlaybackReport) {
        if (savesHistory) reporter.report(sourceId, report, copies)
    }

    private val savesHistory: Boolean get() = !start.isExtra && start.savesHistory
}

private fun newPlaySessionId(): String = Uuid.random().toString()

private fun List<MediaItem>.playableAfter(id: ItemId): MediaItem? =
    dropWhile { it.id != id }.drop(1).firstOrNull { it.isPlayable }

private const val COMMAND_BUFFER = 4
private val COPY_WAIT = 2.seconds
private val VOLUME_SETTLE = 1.seconds
private val CAST_NOTICE_DURATION = 4.seconds
