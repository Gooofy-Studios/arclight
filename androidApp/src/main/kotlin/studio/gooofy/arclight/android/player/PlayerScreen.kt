package studio.gooofy.arclight.android.player

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.compose.ContentFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings
import studio.gooofy.arclight.features.playback.presentation.PlaybackSpeed
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerCommand
import studio.gooofy.arclight.features.playback.presentation.PlayerKeys
import studio.gooofy.arclight.features.playback.presentation.PlayerPrompt
import studio.gooofy.arclight.features.playback.presentation.PlayerShortcut
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.PlayerViewModel
import studio.gooofy.arclight.features.playback.presentation.SwipeSeek
import studio.gooofy.arclight.features.playback.presentation.VideoFit
import studio.gooofy.arclight.features.playback.presentation.VideoZoom
import studio.gooofy.arclight.ui.components.CastingBackdrop
import studio.gooofy.arclight.ui.components.SubtitleInsets
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import studio.gooofy.arclight.ui.PauseScreen
import studio.gooofy.arclight.ui.components.TvScreen

private val CONTROLS_TIMEOUT = 5.seconds
private val FEEDBACK_TIMEOUT = 800.milliseconds
private const val PAUSE_SCREEN_FADE_MILLIS = 600
private const val CONTROLS_FADE_MILLIS = 300
private const val SEEK_HAPTIC_SECONDS = 10f
private val PROMPT_INSET_WITH_CONTROLS = 112.dp

@Composable
fun PlayerScreen(sourceId: SourceId, itemId: ItemId, start: PlaybackStart, onBack: () -> Unit) {
    val capabilities = rememberDeviceCapabilities()
    val context = LocalContext.current
    val viewModel: PlayerViewModel = koinViewModel { parametersOf(sourceId, itemId, start, capabilities, isOnMobileData(context)) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val castReceiver = rememberCastReceiver()
    LaunchedEffect(castReceiver) { viewModel.onAction(PlayerAction.CastTo(castReceiver)) }
    var chosenPortrait by rememberSaveable { mutableStateOf(false) }
    val isPortraitNow = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    var speed by rememberSaveable { mutableDoubleStateOf(PlaybackSpeed.NORMAL) }
    var fit by rememberSaveable { mutableStateOf(VideoFit.Fit) }
    var zoom by remember { mutableStateOf(VideoZoom.None) }
    val restoreOrientation = rememberPlayerOrientation(playerOrientation(chosenPortrait))
    TvScreen(onClosed = {
        restoreOrientation()
        onBack()
    }) { close ->
        BackHandler(onBack = close)
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                when (val current = state) {
                    PlayerState.Preparing -> CircularProgressIndicator(color = ArclightTheme.colors.accent)
                    is PlayerState.Failed -> Text(current.error.userMessage, style = ArclightTheme.typography.body)
                    is PlayerState.AwayFromServer -> AwayFromServerDialog(
                        onPlay = { viewModel.onAction(PlayerAction.PlayAwayFromServer(it)) },
                        onCancel = close,
                    )
                    is PlayerState.Ready -> PlayerContent(
                        ready = current,
                        commands = viewModel.commands,
                        onAction = viewModel::onAction,
                        onBack = close,
                        view = PlayerViewState(
                            speed = speed,
                            onSpeed = { speed = it },
                            fit = fit,
                            onFit = { fit = it },
                            zoom = zoom,
                            onZoom = { zoom = it },
                            onRotate = { chosenPortrait = !isPortraitNow },
                        ),
                    )
                }
            }
        }
    }
}

private class PlayerViewState(
    val speed: Double,
    val onSpeed: (Double) -> Unit,
    val fit: VideoFit,
    val onFit: (VideoFit) -> Unit,
    val zoom: VideoZoom,
    val onZoom: (VideoZoom) -> Unit,
    val onRotate: () -> Unit,
)

@Composable
private fun PlayerContent(ready: PlayerState.Ready, commands: Flow<PlayerCommand>, onAction: (PlayerAction) -> Unit, onBack: () -> Unit, view: PlayerViewState) {
    val isCasting = ready.castingTo != null
    val output = when {
        ready.device != null -> PlaybackOutput.Device
        isCasting -> PlaybackOutput.GoogleCast
        else -> PlaybackOutput.Local
    }
    val engine = rememberPlaybackEngine(ready.plan, ready.stream, ready.downloadsWholeVideo, output) { onAction(PlayerAction.ControlDevice(it)) }
    val close = {
        if (!isCasting) engine.pause()
        onBack()
    }
    BackHandler(onBack = close)
    val levels = rememberSystemLevels()
    val boostsVolume = ready.controls.boostsVolume && engine.supportsVolumeBoost
    LaunchedEffect(levels, engine, boostsVolume) {
        levels?.allowBoost(boostsVolume) { engine.setVolumeBoost(it.toDouble()) }
    }
    val hostView = LocalView.current
    val seekHaptics = remember(hostView) { SteppedHaptics(hostView, SEEK_HAPTIC_SECONDS) }
    val activity = LocalActivity.current as? ComponentActivity
    var showsControls by remember { mutableStateOf(true) }
    var showsChapters by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf<PlayerPanelKind?>(null) }
    var isLocked by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<PlayerFeedback?>(null) }
    var feedbackShown by remember { mutableIntStateOf(0) }
    var hasPlayed by remember { mutableStateOf(false) }
    var interactions by remember { mutableIntStateOf(0) }
    var showsPauseScreen by remember { mutableStateOf(false) }
    val controlsAlpha = remember { Animatable(1f) }

    fun showFeedback(value: PlayerFeedback) {
        feedback = value
        feedbackShown++
    }

    fun setFit(value: VideoFit) {
        view.onFit(value)
        view.onZoom(VideoZoom.None)
        showFeedback(PlayerFeedback.Fit(value.label))
    }

    fun setLocked(locked: Boolean) {
        isLocked = locked
        panel = null
        showsChapters = false
        showsControls = true
        interactions++
    }

    fun skip(seconds: Double) {
        engine.seek(engine.currentTime + seconds)
        interactions++
    }

    fun skipToward(side: ScreenSide) {
        val seconds = ready.controls.skipSeconds
        skip(if (side == ScreenSide.Leading) -seconds.toDouble() else seconds.toDouble())
        val previous = (feedback as? PlayerFeedback.Seek)?.takeIf { it.side == side }?.seconds ?: 0
        showFeedback(PlayerFeedback.Seek(side, previous + seconds))
    }

    fun reportProgress() {
        onAction(PlayerAction.Progressed(engine.currentTime, engine.isPlaying, levels?.volume()?.coerceAtMost(1f)?.toDouble()))
    }

    fun stepVolume(isUp: Boolean) {
        val volume = if (isCasting) engine.stepDeviceVolume(isUp) else levels?.stepSystemVolume(isUp)
        volume?.let { showFeedback(PlayerFeedback.Volume(it)) }
        reportProgress()
    }

    fun changeVolume(change: (SystemLevels) -> Float) {
        if (isCasting || levels == null) return
        showFeedback(PlayerFeedback.Level(ScreenSide.Volume, change(levels), levels.limit(ScreenSide.Volume)))
    }

    fun changeSpeed(isFaster: Boolean) {
        val speed = PlaybackSpeed.stepped(view.speed, isFaster)
        view.onSpeed(speed)
        showFeedback(PlayerFeedback.Fit(PlaybackSpeed.shortLabel(speed)))
    }

    fun toggleSubtitles() {
        val toggle = ready.subtitleToggle ?: return
        onAction(PlayerAction.SelectSubtitle(toggle.streamIndex))
        showFeedback(PlayerFeedback.Fit(toggle.label))
    }

    fun playOrPause() {
        if (ready.prompt is PlayerPrompt.StillWatching) return onAction(PlayerAction.PlayNext)
        engine.togglePlayback()
        showsControls = true
    }

    fun jump(fraction: Double) {
        engine.seek(engine.duration * fraction)
        showsControls = true
    }

    fun goBack() {
        when {
            panel != null -> panel = null
            showsChapters -> showsChapters = false
            else -> close()
        }
    }

    OnPlayerShortcut { shortcut ->
        if (isLocked || ready.castInvitation != null || ready.accountChoice != null) return@OnPlayerShortcut
        when (shortcut) {
            PlayerShortcut.PlayPause -> playOrPause()
            is PlayerShortcut.Skip -> skipToward(if (shortcut.isForward) ScreenSide.Trailing else ScreenSide.Leading)
            is PlayerShortcut.Volume -> if (isCasting && engine.controlsDeviceVolume) stepVolume(shortcut.isUp) else changeVolume { it.step(ScreenSide.Volume, (if (shortcut.isUp) PlayerKeys.VOLUME_STEP else -PlayerKeys.VOLUME_STEP).toFloat()) }
            PlayerShortcut.Mute -> changeVolume(SystemLevels::toggleMute)
            PlayerShortcut.Subtitles -> toggleSubtitles()
            PlayerShortcut.AcceptPrompt -> onAction(PlayerAction.AcceptPrompt)
            is PlayerShortcut.Speed -> changeSpeed(shortcut.isFaster)
            PlayerShortcut.CycleFit -> if (!isCasting) setFit(view.fit.next)
            PlayerShortcut.NextItem -> onAction(PlayerAction.PlayNextItem)
            PlayerShortcut.PreviousItem -> onAction(PlayerAction.PlayPreviousItem)
            is PlayerShortcut.Jump -> jump(shortcut.fraction)
            PlayerShortcut.Back -> goBack()
        }
        interactions++
    }

    OnVolumeKey(isEnabled = if (isCasting) engine.controlsDeviceVolume else levels != null, onStep = ::stepVolume)

    LaunchedEffect(interactions) {
        controlsAlpha.snapTo(1f)
        if (interactions > 0) onAction(PlayerAction.Interacted)
        delay(CONTROLS_TIMEOUT)
        if (!(engine.isPlaying || isLocked) || panel != null || showsChapters) return@LaunchedEffect
        if (!isLocked) controlsAlpha.animateTo(0f, tween(CONTROLS_FADE_MILLIS))
        showsControls = false
        controlsAlpha.snapTo(1f)
    }
    LaunchedEffect(engine.isPlaying, engine.isLoading, panel, isLocked, isCasting, interactions, ready.controls.standbySeconds) {
        showsPauseScreen = false
        if (ready.controls.standbySeconds == PlayerControlSettings.NEVER || engine.isPlaying || engine.isLoading || !hasPlayed || panel != null || isLocked || isCasting) return@LaunchedEffect
        delay(ready.controls.standbySeconds.seconds)
        showsControls = false
        showsPauseScreen = true
    }
    LaunchedEffect(engine.isPlaying, engine.isLoading, interactions, ready.controls.screenOffMinutes) {
        hostView.keepScreenOn = true
        if (ready.controls.screenOffMinutes == PlayerControlSettings.NEVER || engine.isPlaying || engine.isLoading || !ready.canCast) return@LaunchedEffect
        delay(ready.controls.screenOffMinutes.minutes)
        hostView.keepScreenOn = false
    }
    LaunchedEffect(engine.isLoading) {
        if (!engine.isLoading) hasPlayed = true
    }
    LaunchedEffect(feedbackShown) {
        delay(FEEDBACK_TIMEOUT)
        if (feedback?.isTransient == true) feedback = null
    }
    LaunchedEffect(engine) {
        commands.collect { command ->
            when (command) {
                is PlayerCommand.Seek -> engine.seek(command.seconds)
                PlayerCommand.Play -> engine.play()
                PlayerCommand.Pause -> engine.pause()
                is PlayerCommand.SetVolume -> {
                    changeVolume { it.setLevel(ScreenSide.Volume, command.level.toFloat()) }
                    reportProgress()
                }
                PlayerCommand.Close -> close()
            }
        }
    }
    LaunchedEffect(engine) {
        snapshotFlow { engine.currentTime to engine.isPlaying }
            .collect { reportProgress() }
    }
    LaunchedEffect(engine, ready.device) {
        ready.device?.let(engine::updateDevice)
    }
    LaunchedEffect(engine, ready.stream.audioStreamIndex) {
        ready.stream.audioStreamIndex?.let(engine::selectAudioTrack)
    }
    LaunchedEffect(engine, ready.sync) {
        engine.applySync(ready.sync)
    }
    LaunchedEffect(engine, ready.imageSubtitleStreamIndex) {
        engine.selectImageSubtitle(ready.imageSubtitleStreamIndex)
    }
    LaunchedEffect(engine, view.speed) {
        engine.setSpeed(view.speed)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (!isCasting) engine.pause() }
    BackHandler(panel != null) { panel = null }
    val isInPictureInPicture = rememberPictureInPicture(engine)
    val showsChrome = showsControls && !isLocked && !isInPictureInPicture
    ImmersiveMode(showsSystemBars = showsChrome || isCasting)

    val gestures = PlayerGestureHandlers(
        onTap = {
            when {
                showsPauseScreen -> showsControls = true
                panel != null -> panel = null
                showsChapters -> showsChapters = false
                else -> showsControls = !showsControls
            }
            interactions++
        },
        onDoubleTap = ::skipToward,
        onHold = { isHolding ->
            ready.controls.holdSpeed.rate?.let { rate ->
                engine.setSpeed(if (isHolding) rate else view.speed)
                feedback = if (isHolding) PlayerFeedback.Fast(PlaybackSpeed.shortLabel(rate)) else null
            }
        },
        onSwipeStart = { side -> levels?.let { showFeedback(PlayerFeedback.Level(side, it.begin(side), it.limit(side))) } },
        onSwipe = { side, delta -> levels?.let { showFeedback(PlayerFeedback.Level(side, it.adjust(side, delta), it.limit(side))) } },
        onSwipeEnd = {
            feedbackShown++
            reportProgress()
        },
        onScrubStart = {
            seekHaptics.begin(engine.currentTime.toFloat())
            showFeedback(PlayerFeedback.Scrub(engine.currentTime, engine.currentTime))
        },
        onScrub = { fraction ->
            (feedback as? PlayerFeedback.Scrub)?.let {
                val target = SwipeSeek.target(it.start, fraction.toDouble(), engine.duration)
                seekHaptics.play(target.toFloat(), isAtEdge = target <= 0.0 || target >= engine.duration)
                feedback = it.copy(target = target)
            }
        },
        onScrubEnd = {
            (feedback as? PlayerFeedback.Scrub)?.let { engine.seek(it.target) }
            feedback = null
            interactions++
        },
        onPinch = { setFit(view.fit.pinched(it)) },
        onZoom = { factor ->
            val zoomed = view.zoom.scaled(factor)
            view.onZoom(zoomed)
            showFeedback(PlayerFeedback.Fit(zoomed.label))
        },
        onZoomEnd = { view.onZoom(view.zoom.settled()) },
    )
    val controlActions = PlayerControlActions(
        close = close,
        interact = { interactions++ },
        openPanel = {
            panel = it
            interactions++
        },
        showChapters = {
            showsChapters = it
            interactions++
        },
        lock = { setLocked(true) },
        rotate = {
            view.onRotate()
            interactions++
        },
        cycleFit = { setFit(view.fit.next) },
        pictureInPicture = { activity?.let { enterPictureInPicture(it, engine) } },
        cast = {
            panel = PlayerPanelKind.Cast
            interactions++
        },
        skip = ::skip,
    )

    val gestureOptions = PlayerGestureOptions(
        isLocked = isLocked || panel != null || isInPictureInPicture || isCasting,
        controls = ready.controls,
    )

    BoxWithConstraints(Modifier.fillMaxSize().playerGestures(gestureOptions, gestures)) {
        val isPortrait = maxHeight > maxWidth
        val castingLabel = ready.castingLabel
        Box(Modifier.fillMaxSize().zoomed(view.zoom), contentAlignment = Alignment.Center) {
            ContentFrame(engine.player, contentScale = view.fit.contentScale)
            if (castingLabel == null && !showsPauseScreen) ImageSubtitleOverlay(engine, ready.subtitleStyle.position)
        }
        if (castingLabel != null) {
            CastingBackdrop(ready.plan.item)
            CastingControls(engine, ready, castingLabel, showsChapters, onAction, controlActions)
        } else {
            AnimatedVisibility(showsPauseScreen && !isInPictureInPicture, enter = fadeIn(tween(PAUSE_SCREEN_FADE_MILLIS)), exit = fadeOut()) {
                PauseScreen(ready.plan.item, engine.currentTime, engine.duration, rememberPauseClock(engine.duration - engine.currentTime, view.speed)) {
                    engine.play()
                    interactions++
                }
            }
            if (showsChrome) Box(Modifier.onEveryTouch { interactions++ }.graphicsLayer { alpha = controlsAlpha.value }) {
                PlayerControls(
                    engine = engine,
                    ready = ready,
                    isPortrait = isPortrait,
                    speed = view.speed,
                    showsChapters = showsChapters,
                    onAction = onAction,
                    actions = controlActions,
                )
            }
            AnimatedVisibility(isLocked && showsControls && !isInPictureInPicture, enter = fadeIn(), exit = fadeOut()) {
                LockedControls(engine, onUnlock = { setLocked(false) }) { interactions++ }
            }
            if (engine.isLoading && !isInPictureInPicture) {
                PlayerLoadingView(isConverted = ready.stream.isTranscoded, hasStarted = hasPlayed)
            }
            if (!showsPauseScreen) SubtitleOverlay(
                ready = ready,
                engine = engine,
                screen = DpSize(maxWidth, maxHeight),
                showsSample = panel == PlayerPanelKind.SubtitleStyle,
            )
        }
        feedback?.takeUnless { isInPictureInPicture }?.let { value ->
            PlayerFeedbackView(value) { side, level -> levels?.let { showFeedback(PlayerFeedback.Level(side, it.setLevel(side, level), it.limit(side))) } }
        }
        ready.prompt?.takeUnless { isInPictureInPicture || showsPauseScreen }?.let { prompt ->
            PromptOverlay(
                prompt,
                engine.currentTime,
                onAction,
                onStop = close,
                modifier = Modifier
                    .safeDrawingPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = if (showsChrome || isCasting) PROMPT_INSET_WITH_CONTROLS else SubtitleInsets.Resting),
            )
        }
        ready.castNotice?.let { CastNotice(it, Modifier.align(Alignment.TopCenter)) }
        if (!isInPictureInPicture) {
            PanelLayer(panel, isSheet = isPortrait) { kind ->
                PlayerPanelContent(kind, engine, ready, isPortrait, view.speed, view.onSpeed, onAction) {
                    panel = it
                    interactions++
                }
            }
        }
        ready.accountChoice?.let { choice ->
            CastAccountDialog(choice) { onAction(PlayerAction.ChooseCastAccount(it)) }
        }
        ready.castInvitation?.let { invitation ->
            CastInvitationDialog(invitation) { onAction(PlayerAction.AnswerCast(it)) }
        }
        engine.errorMessage?.takeUnless { isInPictureInPicture }?.let { message ->
            PlaybackErrorDialog(ready, message, onShowVersions = { panel = PlayerPanelKind.Version }, onAction = onAction, onClose = close)
        }
    }
}

@Composable
private fun CastNotice(text: String, modifier: Modifier) {
    Text(
        text,
        style = ArclightTheme.typography.bodyStrong,
        color = Color.White,
        modifier = modifier
            .safeDrawingPadding()
            .padding(top = ArclightSpace.xl)
            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
            .padding(horizontal = ArclightSpace.m, vertical = ArclightSpace.xs),
    )
}

@Composable
private fun PanelLayer(panel: PlayerPanelKind?, isSheet: Boolean, content: @Composable (PlayerPanelKind) -> Unit) {
    var shown by remember { mutableStateOf(panel) }
    if (panel != null) shown = panel
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(panel != null, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (shown == PlayerPanelKind.SubtitleStyle) 0.15f else 0.5f)))
        }
        val alignment = when {
            shown == PlayerPanelKind.Info -> Alignment.Center
            isSheet -> Alignment.BottomCenter
            else -> Alignment.CenterEnd
        }
        AnimatedVisibility(
            visible = panel != null,
            modifier = Modifier.align(alignment).safeDrawingPadding(),
            enter = panelEnter(shown, isSheet),
            exit = panelExit(shown, isSheet),
        ) {
            shown?.let { content(it) }
        }
    }
}

private fun panelEnter(kind: PlayerPanelKind?, isSheet: Boolean) = when {
    kind == PlayerPanelKind.Info -> fadeIn() + scaleIn(initialScale = 0.96f)
    isSheet -> slideInVertically { it }
    else -> slideInHorizontally { it }
}

private fun panelExit(kind: PlayerPanelKind?, isSheet: Boolean) = when {
    kind == PlayerPanelKind.Info -> fadeOut() + scaleOut(targetScale = 0.96f)
    isSheet -> slideOutVertically { it }
    else -> slideOutHorizontally { it }
}

@Composable
private fun LockedControls(engine: PlaybackEngine, onUnlock: () -> Unit, onInteract: () -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(ArclightSpace.m)) {
        UnlockButton(Modifier.align(Alignment.CenterStart), onUnlock)
        Box(Modifier.align(Alignment.BottomCenter)) {
            PlayPauseButton(engine.isPlaying, engine.playedFraction, {
                engine.togglePlayback()
                onInteract()
            })
        }
    }
}

@Composable
private fun UnlockButton(modifier: Modifier, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Row(
        modifier.clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(RoundButtonSize).background(colors.accent, CircleShape), contentAlignment = Alignment.Center) {
            Icon(ArclightIcons.Unlock, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(21.dp))
        }
        Text("Tap to unlock", style = ArclightTheme.typography.bodyStrong)
    }
}

@Composable
internal fun rememberPlayerOrientation(orientation: Int): () -> Unit {
    val activity = LocalActivity.current ?: return {}
    val original = remember(activity) { activity.requestedOrientation }
    SideEffect {
        activity.requestedOrientation = orientation
    }
    DisposableEffect(activity) { onDispose { activity.requestedOrientation = original } }
    return { activity.requestedOrientation = original }
}

private fun playerOrientation(chosenPortrait: Boolean): Int =
    if (chosenPortrait) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

@Composable
private fun ImmersiveMode(showsSystemBars: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    SideEffect {
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (showsSystemBars) controller.show(WindowInsetsCompat.Type.systemBars()) else controller.hide(WindowInsetsCompat.Type.systemBars())
    }
    DisposableEffect(controller) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

private fun Modifier.zoomed(zoom: VideoZoom): Modifier = graphicsLayer {
    scaleX = zoom.scale.toFloat()
    scaleY = zoom.scale.toFloat()
}

private val VideoFit.contentScale: ContentScale
    get() = when (this) {
        VideoFit.Fit -> ContentScale.Fit
        VideoFit.Fill -> ContentScale.Crop
        VideoFit.Stretch -> ContentScale.FillBounds
    }

private fun Modifier.onEveryTouch(onTouch: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onTouch()
    }
}


