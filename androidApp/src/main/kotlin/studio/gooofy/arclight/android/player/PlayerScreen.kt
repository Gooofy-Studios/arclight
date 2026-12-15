package studio.gooofy.arclight.android.player

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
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
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerCommand
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.PlayerViewModel
import studio.gooofy.arclight.ui.theme.ArclightTheme
import kotlin.time.Duration.Companion.seconds

private val CONTROLS_TIMEOUT = 3.seconds
private val SUBTITLE_INSET_WITH_CONTROLS = 120.dp
private val SUBTITLE_INSET = 24.dp
private val TOP_BAR_HEIGHT = 72.dp
private val PROMPT_INSET_WITH_CONTROLS = 104.dp

@Composable
fun PlayerScreen(sourceId: SourceId, itemId: ItemId, start: PlaybackStart, onBack: () -> Unit) {
    val capabilities = rememberDeviceCapabilities()
    val viewModel: PlayerViewModel = koinViewModel { parametersOf(sourceId, itemId, start, capabilities) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            when (val current = state) {
                PlayerState.Preparing -> CircularProgressIndicator(color = ArclightTheme.colors.accent)
                is PlayerState.Failed -> Text(current.error.userMessage, style = ArclightTheme.typography.body)
                is PlayerState.Ready -> PlayerContent(current, viewModel.commands, viewModel::onAction, onBack)
            }
        }
    }
}

@Composable
private fun PlayerContent(ready: PlayerState.Ready, commands: Flow<PlayerCommand>, onAction: (PlayerAction) -> Unit, onBack: () -> Unit) {
    val engine = rememberPlaybackEngine(ready.plan, ready.stream)
    var showsControls by remember { mutableStateOf(true) }
    var showsDiagnostics by remember { mutableStateOf(false) }
    var showsChapters by remember { mutableStateOf(false) }
    var isMenuOpen by remember { mutableStateOf(false) }
    var interactions by remember { mutableIntStateOf(0) }

    LaunchedEffect(interactions) {
        if (interactions > 0) onAction(PlayerAction.Interacted)
        delay(CONTROLS_TIMEOUT)
        if (engine.isPlaying && !isMenuOpen && !showsChapters) showsControls = false
    }
    LaunchedEffect(engine) {
        commands.collect { command ->
            when (command) {
                is PlayerCommand.Seek -> engine.seek(command.seconds)
                PlayerCommand.Pause -> engine.pause()
            }
        }
    }
    LaunchedEffect(engine) {
        snapshotFlow { engine.currentTime to engine.isPlaying }
            .collect { (position, isPlaying) -> onAction(PlayerAction.Progressed(position, isPlaying)) }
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
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { engine.pause() }
    val isInPictureInPicture = rememberPictureInPicture(engine)
    val showsChrome = showsControls && !isInPictureInPicture
    ImmersiveMode(showsSystemBars = showsChrome)

    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = null, indication = null) {
                if (showsChapters) showsChapters = false else showsControls = !showsControls
                interactions++
            },
    ) {
        ContentFrame(engine.player, Modifier.align(Alignment.Center))
        ImageSubtitleOverlay(engine, ready.subtitleStyle.position)
        AnimatedVisibility(showsChrome, enter = fadeIn(), exit = fadeOut()) {
            PlayerChrome(
                engine = engine,
                ready = ready,
                onAction = onAction,
                onBack = onBack,
                showsDiagnostics = showsDiagnostics,
                onToggleDiagnostics = {
                    showsDiagnostics = !showsDiagnostics
                    interactions++
                },
                onMenuOpenChange = {
                    isMenuOpen = it
                    interactions++
                },
                onInteract = { interactions++ },
                showsChapters = showsChapters,
                onShowChapters = {
                    showsChapters = it
                    interactions++
                },
            )
        }
        SubtitleOverlay(
            ready = ready,
            engine = engine,
            topInset = if (showsChrome) TOP_BAR_HEIGHT else SUBTITLE_INSET,
            bottomInset = if (showsChrome) SUBTITLE_INSET_WITH_CONTROLS else SUBTITLE_INSET,
        )
        ready.prompt?.takeUnless { isInPictureInPicture }?.let { prompt ->
            PromptOverlay(
                prompt,
                onAction,
                onStop = onBack,
                modifier = Modifier
                    .safeDrawingPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = if (showsChrome) PROMPT_INSET_WITH_CONTROLS else SUBTITLE_INSET),
            )
        }
        if (!isInPictureInPicture && (showsDiagnostics || engine.errorMessage != null)) {
            DiagnosticsOverlay(
                rows = engine.diagnosticRows,
                error = engine.errorMessage,
                modifier = Modifier.safeDrawingPadding().padding(start = 16.dp, top = TOP_BAR_HEIGHT),
            )
        }
    }
}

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
