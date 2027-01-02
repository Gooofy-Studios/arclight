package studio.gooofy.arclight.android.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.compose.ContentFrame
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import studio.gooofy.arclight.android.open
import studio.gooofy.arclight.android.player.EngineFollowsCommands
import studio.gooofy.arclight.android.player.EngineFollowsState
import studio.gooofy.arclight.android.player.ImageSubtitleOverlay
import studio.gooofy.arclight.android.player.PlaybackEngine
import studio.gooofy.arclight.android.player.PlaybackOutput
import studio.gooofy.arclight.android.player.PlayerLoadingView
import studio.gooofy.arclight.android.player.ScreenOffWhenPaused
import studio.gooofy.arclight.android.player.ScreenSide
import studio.gooofy.arclight.android.player.StandbyWhenPaused
import studio.gooofy.arclight.android.player.SubtitleOverlay
import studio.gooofy.arclight.android.player.contentScale
import studio.gooofy.arclight.android.player.isOnMobileData
import studio.gooofy.arclight.android.player.rememberDeviceCapabilities
import studio.gooofy.arclight.android.player.rememberPauseClock
import studio.gooofy.arclight.android.player.rememberPlaybackEngine
import studio.gooofy.arclight.android.player.rememberSystemLevels
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.TvOutputSettings
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerCommand
import studio.gooofy.arclight.features.playback.presentation.PlayerPrompt
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.PlayerViewModel
import studio.gooofy.arclight.ui.PauseScreen
import studio.gooofy.arclight.ui.components.TvScreen

private val ControlsTimeout = 5.seconds
private const val STANDBY_FADE_MILLIS = 600
private val SkipInset = 42.dp
private val SkipInsetWithControls = 128.dp
private val SubtitleLift = 54.dp

private enum class TvPlayerFocus { Video, Controls, Skip, UpNext }

@Composable
fun TvPlayerScreen(sourceId: SourceId, itemId: ItemId, start: PlaybackStart, onBack: () -> Unit) {
    val preferences: PlaybackPreferences = koinInject()
    val output by preferences.tvOutput.collectAsStateWithLifecycle()
    val capabilities = rememberDeviceCapabilities(output.sendsOriginalSound)
    val context = LocalContext.current
    val viewModel: PlayerViewModel = koinViewModel { parametersOf(sourceId, itemId, start, capabilities, isOnMobileData(context)) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    TvScreen(onBack) { close ->
        BackHandler(onBack = close)
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            when (val current = state) {
                PlayerState.Preparing -> WaitingForPlayer()
                is PlayerState.Failed -> PlayerFailed(current.error.userMessage, close)
                is PlayerState.AwayFromServer -> TvAwayFromServerPanel(onPlay = { viewModel.onAction(PlayerAction.PlayAwayFromServer(it)) }, onCancel = close)
                is PlayerState.Ready -> {
                    val isDisplayReady = rememberMatchedDisplay(current.plan.version.video?.details?.frameRate, output.matchesFrameRate)
                    if (isDisplayReady) TvPlayer(current, output, viewModel.commands, viewModel::onAction, preferences::setTvOutput, close) else WaitingForPlayer()
                }
            }
        }
    }
}

@Composable
private fun WaitingForPlayer() {
    val entry = rememberEntry()
    TvPage(entry) { PlayerLoadingView(isConverted = false, hasStarted = false, Modifier.entersAt(entry).focusable()) }
}

@Composable
private fun PlayerFailed(message: String, onClose: () -> Unit) {
    val entry = rememberEntry()
    TvPage(entry) { TvMessage("This can't play", message, Modifier.align(Alignment.Center), "Close", entry, onAction = onClose) }
}

@Composable
private fun TvPlayer(
    ready: PlayerState.Ready,
    output: TvOutputSettings,
    commands: Flow<PlayerCommand>,
    onAction: (PlayerAction) -> Unit,
    onOutputChange: (TvOutputSettings) -> Unit,
    onBack: () -> Unit,
) {
    val engine = rememberPlaybackEngine(ready.plan, ready.stream, ready.bufferSize, PlaybackOutput.Local) {}
    val view = remember { TvPlayerView() }
    val remote = TvPlayerRemote(engine, ready, view, onAction)
    var hasPlayed by remember { mutableStateOf(false) }
    val close = {
        engine.pause()
        onBack()
    }
    LaunchedEffect(engine.isLoading) { if (!engine.isLoading) hasPlayed = true }
    LaunchedEffect(engine, output.sendsOriginalSound) { engine.setSendsOriginalSound(output.sendsOriginalSound) }
    LaunchedEffect(view.interactions) { if (view.interactions > 0) onAction(PlayerAction.Interacted) }
    HidesControls(engine, view)
    StandbyWhenPaused(engine, ready.controls, isBlocked = !hasPlayed || view.panel != null || view.seekTarget != null || ready.prompt is PlayerPrompt.StillWatching, view.interactions) { isStandby ->
        if (isStandby) view.showsControls = false
        view.isStandby = isStandby
    }
    ScreenOffWhenPaused(engine, ready, view.interactions)
    EngineFollowsState(engine, ready, view.speed)
    ReportsProgress(engine, commands, onAction, close)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { engine.pause() }

    BackHandler {
        when {
            view.isStandby -> view.interact()
            view.seekTarget != null -> remote.cancelSeek()
            ready.prompt is PlayerPrompt.UpNext -> onAction(PlayerAction.DismissUpNext)
            view.showsControls -> view.showsControls = false
            else -> close()
        }
    }
    PlayerLayers(ready, engine, view, remote, hasPlayed, onAction)
    view.panel?.let { TvPlayerPanelContent(it, engine, ready, view, output, onOutputChange, onAction) }
    TvPlayerDialogs(ready, engine.errorMessage.takeIf { view.panel == null }, onAction, onShowVersions = { view.open(TvPlayerPanel.Version) }, onClose = close)
}

@Composable
private fun HidesControls(engine: PlaybackEngine, view: TvPlayerView) {
    LaunchedEffect(view.interactions, view.panel, engine.isPlaying) {
        if (view.panel != null || !engine.isPlaying) return@LaunchedEffect
        delay(ControlsTimeout)
        view.showsControls = false
    }
}

@Composable
private fun ReportsProgress(engine: PlaybackEngine, commands: Flow<PlayerCommand>, onAction: (PlayerAction) -> Unit, onClose: () -> Unit) {
    val levels = rememberSystemLevels()
    fun report() = onAction(PlayerAction.Progressed(engine.currentTime, engine.isPlaying, levels?.volume()?.coerceAtMost(1f)?.toDouble()))
    EngineFollowsCommands(
        engine,
        commands,
        onSetVolume = {
            levels?.setLevel(ScreenSide.Volume, it.toFloat())
            report()
        },
        onClose = onClose,
    )
    LaunchedEffect(engine) {
        snapshotFlow { engine.currentTime to engine.isPlaying }.collect { report() }
    }
}

@Composable
private fun PlayerLayers(ready: PlayerState.Ready, engine: PlaybackEngine, view: TvPlayerView, remote: TvPlayerRemote, hasPlayed: Boolean, onAction: (PlayerAction) -> Unit) {
    val prompt = ready.prompt
    val showsUpNext = prompt is PlayerPrompt.UpNext && view.seekTarget == null && !view.isStandby
    val showsControls = view.showsControls && view.seekTarget == null && !showsUpNext
    val focus = when {
        showsUpNext -> TvPlayerFocus.UpNext
        showsControls -> TvPlayerFocus.Controls
        prompt is PlayerPrompt.Skip && view.seekTarget == null && !view.isStandby -> TvPlayerFocus.Skip
        else -> TvPlayerFocus.Video
    }
    val entries = remember { TvPlayerFocus.entries.associateWith { FocusRequester() } }
    LaunchedEffect(focus) {
        do withFrameNanos {} while (!entries.getValue(focus).requestFocus())
    }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent(remote::handle)
            .focusProperties { onEnter = { entries.getValue(focus).requestFocus() } }
            .focusGroup(),
    ) {
        Box(Modifier.fillMaxSize().entersAt(entries.getValue(TvPlayerFocus.Video)).focusProperties { canFocus = focus == TvPlayerFocus.Video }.focusable(), contentAlignment = Alignment.Center) {
            ContentFrame(engine.player, contentScale = view.fit.contentScale)
            if (!view.isStandby) ImageSubtitleOverlay(engine, ready.subtitleStyle.position)
        }
        if (engine.isLoading) PlayerLoadingView(isConverted = ready.stream.isTranscoded, hasStarted = hasPlayed)
        AnimatedVisibility(view.isStandby, enter = fadeIn(tween(STANDBY_FADE_MILLIS)), exit = fadeOut()) {
            PauseScreen(ready.plan.item, engine.currentTime, engine.duration, rememberPauseClock(engine.duration - engine.currentTime, view.speed), engine::play)
        }
        val controlsAlpha by animateFloatAsState(if (view.panel == null) 1f else 0f)
        AnimatedVisibility(showsControls, Modifier.graphicsLayer { alpha = controlsAlpha }, enter = fadeIn(), exit = fadeOut()) {
            TvPlayerControls(ready, engine, view, remote, entries.getValue(TvPlayerFocus.Controls), onAction)
        }
        view.seekTarget?.let { TvSeekView(ready, engine, it, view.speed) }
        if (hasPlayed && !view.isStandby && view.seekTarget == null) {
            val screen = DpSize(maxWidth, maxHeight)
            val lift = if (view.panel == null && showsControls) SubtitleLift else 0.dp
            Box(Modifier.fillMaxHeight().width(if (view.panel != null) maxWidth - TvPanelWidth else maxWidth).offset(y = -lift)) {
                SubtitleOverlay(ready, engine, screen, showsSample = view.panel == TvPlayerPanel.SubtitleStyle)
            }
        }
        if (prompt is PlayerPrompt.Skip && view.seekTarget == null && !view.isStandby) {
            val bottom = if (showsControls) SkipInsetWithControls else SkipInset
            TvSkipButton(prompt, engine.currentTime, Modifier.align(Alignment.BottomEnd).padding(end = TvSpace.edge, bottom = bottom).entersAt(entries.getValue(TvPlayerFocus.Skip))) {
                onAction(PlayerAction.Skip)
            }
        }
        if (prompt is PlayerPrompt.UpNext && showsUpNext) TvUpNext(prompt, entries.getValue(TvPlayerFocus.UpNext), onAction)
    }
}
