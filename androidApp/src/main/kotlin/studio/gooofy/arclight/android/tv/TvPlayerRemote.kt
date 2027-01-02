package studio.gooofy.arclight.android.tv

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import org.koin.android.ext.android.get
import studio.gooofy.arclight.android.play
import studio.gooofy.arclight.android.player.PlaybackEngine
import studio.gooofy.arclight.features.playback.presentation.PlaybackSpeed
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerPrompt
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.VideoFit

private const val SLOW_REPEATS = 20
private const val FAST_SEEK = 3

@Stable
class TvPlayerView {
    var showsControls by mutableStateOf(true)
    var isStandby by mutableStateOf(false)
    var panel by mutableStateOf<TvPlayerPanel?>(null)
    var seekTarget by mutableStateOf<Double?>(null)
    var speed by mutableDoubleStateOf(PlaybackSpeed.NORMAL)
    var fit by mutableStateOf(VideoFit.Fit)
    var interactions by mutableIntStateOf(0)
        private set
    var playsAfterSeek = false

    fun interact() {
        interactions++
    }

    fun open(panel: TvPlayerPanel?) {
        this.panel = panel
        interact()
    }
}

class TvPlayerRemote(private val engine: PlaybackEngine, private val ready: PlayerState.Ready, private val view: TvPlayerView, private val onAction: (PlayerAction) -> Unit) {
    fun handle(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown || event.key == Key.Back) return false
        val wasStandby = view.isStandby
        view.interact()
        return when {
            wasStandby -> leaveStandby(event.key)
            view.seekTarget != null -> whileSeeking(event)
            ready.prompt is PlayerPrompt.UpNext -> mediaKey(event.key)
            view.showsControls -> mediaKey(event.key) || withControls(event)
            else -> mediaKey(event.key) || withoutControls(event)
        }
    }

    fun togglePlayback() {
        engine.togglePlayback()
        view.showsControls = true
        view.interact()
    }

    fun skip(isForward: Boolean) {
        val seconds = ready.controls.skipSeconds
        engine.seek(engine.currentTime + if (isForward) seconds else -seconds)
        view.interact()
    }

    fun cancelSeek() {
        if (view.playsAfterSeek) engine.play()
        endSeek()
    }

    private fun leaveStandby(key: Key): Boolean {
        if (key.isConfirm || key == Key.MediaPlayPause || key == Key.MediaPlay) engine.play()
        view.showsControls = true
        return true
    }

    private fun mediaKey(key: Key): Boolean {
        when (key) {
            Key.MediaPlayPause -> togglePlayback()
            Key.MediaPlay -> engine.play()
            Key.MediaPause -> engine.pause()
            Key.MediaNext -> onAction(PlayerAction.PlayNextItem)
            Key.MediaPrevious -> onAction(PlayerAction.PlayPreviousItem)
            else -> return false
        }
        return true
    }

    private fun withControls(event: KeyEvent): Boolean {
        if (event.key.isMediaSeek) return startSeek(event)
        if (event.key != Key.DirectionUp || ready.prompt != null) return false
        return startSeek()
    }

    private fun withoutControls(event: KeyEvent): Boolean {
        when {
            event.key.seeksForward != null -> startSeek(event)
            event.key == Key.DirectionUp || event.key == Key.DirectionDown -> view.showsControls = true
            !event.key.isConfirm || ready.prompt != null -> return false
            event.isNewPress -> togglePlayback()
        }
        return true
    }

    private fun startSeek(event: KeyEvent? = null): Boolean {
        if (engine.duration <= 0) return true
        view.playsAfterSeek = engine.isPlaying
        view.seekTarget = engine.currentTime
        engine.pause()
        event?.let(::moveSeek)
        return true
    }

    private fun whileSeeking(event: KeyEvent): Boolean {
        if (event.key.seeksForward != null) moveSeek(event)
        else if (event.isNewPress && (event.key.isConfirm || event.key == Key.MediaPlayPause || event.key == Key.MediaPlay)) playFromTarget()
        return true
    }

    private fun moveSeek(event: KeyEvent) {
        val isForward = event.key.seeksForward ?: return
        val step = heldSeekStep(ready.controls.skipSeconds, event.nativeKeyEvent.repeatCount)
        view.seekTarget = view.seekTarget?.let { (it + if (isForward) step else -step).coerceIn(0.0, engine.duration) }
    }

    private fun playFromTarget() {
        view.seekTarget?.let(engine::seek)
        engine.play()
        endSeek()
    }

    private fun endSeek() {
        view.seekTarget = null
        view.showsControls = false
    }
}

internal fun heldSeekStep(skipSeconds: Int, repeats: Int): Int = if (repeats < SLOW_REPEATS) skipSeconds else skipSeconds * FAST_SEEK

private val KeyEvent.isNewPress get() = nativeKeyEvent.repeatCount == 0

private val Key.isConfirm get() = this == Key.DirectionCenter || this == Key.Enter || this == Key.NumPadEnter

private val Key.isMediaSeek get() = this == Key.MediaFastForward || this == Key.MediaRewind

private val Key.seeksForward: Boolean?
    get() = when (this) {
        Key.DirectionRight, Key.MediaFastForward -> true
        Key.DirectionLeft, Key.MediaRewind -> false
        else -> null
    }
