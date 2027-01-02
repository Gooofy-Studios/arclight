package studio.gooofy.arclight.android.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings
import studio.gooofy.arclight.features.playback.presentation.PlayerCommand
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@Composable
fun EngineFollowsState(engine: PlaybackEngine, ready: PlayerState.Ready, speed: Double) {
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
    LaunchedEffect(engine, speed) {
        engine.setSpeed(speed)
    }
}

@Composable
fun EngineFollowsCommands(engine: PlaybackEngine, commands: Flow<PlayerCommand>, onSetVolume: (Double) -> Unit, onClose: () -> Unit) {
    LaunchedEffect(engine) {
        commands.collect { command ->
            when (command) {
                is PlayerCommand.Seek -> engine.seek(command.seconds)
                PlayerCommand.Play -> engine.play()
                PlayerCommand.Pause -> engine.pause()
                is PlayerCommand.SetVolume -> onSetVolume(command.level)
                PlayerCommand.Close -> onClose()
            }
        }
    }
}

@Composable
fun StandbyWhenPaused(engine: PlaybackEngine, controls: PlayerControlSettings, isBlocked: Boolean, interactions: Int, onChange: (isStandby: Boolean) -> Unit) {
    LaunchedEffect(engine.isPlaying, engine.isLoading, isBlocked, interactions, controls.standbySeconds) {
        onChange(false)
        if (controls.standbySeconds == PlayerControlSettings.NEVER || engine.isPlaying || engine.isLoading || isBlocked) return@LaunchedEffect
        delay(controls.standbySeconds.seconds)
        onChange(true)
    }
}

@Composable
fun ScreenOffWhenPaused(engine: PlaybackEngine, ready: PlayerState.Ready, interactions: Int) {
    val view = LocalView.current
    LaunchedEffect(engine.isPlaying, engine.isLoading, interactions, ready.controls.screenOffMinutes) {
        view.keepScreenOn = true
        if (ready.controls.screenOffMinutes == PlayerControlSettings.NEVER || engine.isPlaying || engine.isLoading || !ready.canCast) return@LaunchedEffect
        delay(ready.controls.screenOffMinutes.minutes)
        view.keepScreenOn = false
    }
}
