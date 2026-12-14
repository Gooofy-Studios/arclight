package studio.gooofy.arclight.android.player

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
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
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.PlayerViewModel
import kotlin.time.Duration.Companion.seconds

private val CONTROLS_TIMEOUT = 3.seconds
private val SUBTITLE_INSET_WITH_CONTROLS = 96.dp
private val SUBTITLE_INSET = 24.dp
private val TOP_BAR_HEIGHT = 56.dp

@Composable
fun PlayerScreen(sourceId: SourceId, itemId: ItemId, onBack: () -> Unit) {
    val capabilities = rememberDeviceCapabilities()
    val viewModel: PlayerViewModel = koinViewModel { parametersOf(sourceId, itemId, capabilities) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    MaterialTheme(colorScheme = darkColorScheme()) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                when (val current = state) {
                    PlayerState.Preparing -> CircularProgressIndicator()
                    is PlayerState.Failed -> Text(current.error.userMessage)
                    is PlayerState.Ready -> PlayerContent(current, viewModel::onAction, onBack)
                }
            }
        }
    }
}

@Composable
private fun PlayerContent(ready: PlayerState.Ready, onAction: (PlayerAction) -> Unit, onBack: () -> Unit) {
    val engine = rememberPlaybackEngine(ready.plan, ready.stream)
    var showsControls by remember { mutableStateOf(true) }
    var showsDiagnostics by remember { mutableStateOf(false) }
    var isMenuOpen by remember { mutableStateOf(false) }
    var interactions by remember { mutableIntStateOf(0) }

    LaunchedEffect(interactions) {
        delay(CONTROLS_TIMEOUT)
        if (engine.isPlaying && !isMenuOpen) showsControls = false
    }
    LaunchedEffect(engine) {
        snapshotFlow { engine.currentTime to engine.isPlaying }
            .collect { (position, isPlaying) -> onAction(PlayerAction.Progressed(position, isPlaying)) }
    }
    LaunchedEffect(engine, ready.stream.audioStreamIndex) {
        ready.stream.audioStreamIndex?.let(engine::selectAudioTrack)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { engine.pause() }
    ImmersiveMode(showsSystemBars = showsControls)

    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = null, indication = null) {
                showsControls = !showsControls
                interactions++
            },
    ) {
        ContentFrame(engine.player, Modifier.align(Alignment.Center))
        AnimatedVisibility(showsControls, enter = fadeIn(), exit = fadeOut()) {
            Box {
                PlayerControls(engine, onInteract = { interactions++ })
                PlayerTopBar(
                    ready = ready,
                    onAction = onAction,
                    onBack = onBack,
                    onToggleDiagnostics = { showsDiagnostics = !showsDiagnostics },
                    onMenuOpenChange = {
                        isMenuOpen = it
                        interactions++
                    },
                )
            }
        }
        SubtitleOverlay(
            subtitles = ready.subtitles,
            engine = engine,
            bottomInset = if (showsControls) SUBTITLE_INSET_WITH_CONTROLS else SUBTITLE_INSET,
        )
        if (showsDiagnostics || engine.errorMessage != null) {
            DiagnosticsOverlay(
                rows = engine.diagnosticRows,
                error = engine.errorMessage,
                modifier = Modifier.safeDrawingPadding().padding(start = 16.dp, top = TOP_BAR_HEIGHT),
            )
        }
    }
}

@Composable
private fun PlayerTopBar(
    ready: PlayerState.Ready,
    onAction: (PlayerAction) -> Unit,
    onBack: () -> Unit,
    onToggleDiagnostics: () -> Unit,
    onMenuOpenChange: (Boolean) -> Unit,
) {
    val plan = ready.plan
    val stream = ready.stream
    Row(Modifier.fillMaxWidth().safeDrawingPadding(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        Box(Modifier.weight(1f))
        if (plan.subtitleTracks.isNotEmpty()) {
            SubtitleMenu(
                tracks = plan.subtitleTracks,
                selected = ready.subtitles.streamIndex,
                onSelect = { onAction(PlayerAction.SelectSubtitle(it)) },
                onOpenChange = onMenuOpenChange,
            )
        }
        if (plan.audioTracks.size > 1) {
            AudioMenu(
                tracks = plan.audioTracks,
                selected = stream.audioStreamIndex,
                convertsAudio = stream.isTranscoded,
                onSelect = { onAction(PlayerAction.SelectAudio(it)) },
                onOpenChange = onMenuOpenChange,
            )
        }
        if (plan.qualities.size > 1) {
            QualityMenu(
                options = plan.qualities,
                selected = stream.quality,
                onSelect = { onAction(PlayerAction.SelectQuality(it)) },
                onOpenChange = onMenuOpenChange,
            )
        }
        IconButton(onClick = onToggleDiagnostics) { Icon(Icons.Outlined.Info, contentDescription = "Diagnostics") }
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
