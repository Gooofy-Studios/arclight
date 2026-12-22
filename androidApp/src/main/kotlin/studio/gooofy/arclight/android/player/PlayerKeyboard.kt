package studio.gooofy.arclight.android.player

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import studio.gooofy.arclight.android.OnKeyDown
import studio.gooofy.arclight.features.playback.presentation.PlayerKeys
import studio.gooofy.arclight.features.playback.presentation.PlayerShortcut

@Composable
fun OnPlayerShortcut(onShortcut: (PlayerShortcut) -> Unit) {
    OnKeyDown { event ->
        val key = event.playerKey?.let(PlayerKeys::of) ?: return@OnKeyDown false
        if (event.repeatCount == 0 || key.repeats) onShortcut(key.shortcut)
        true
    }
}

@Composable
fun OnVolumeKey(isEnabled: Boolean, onStep: (isUp: Boolean) -> Unit) {
    OnKeyDown { event ->
        val isUp = event.isVolumeUp ?: return@OnKeyDown false
        if (isEnabled) onStep(isUp)
        isEnabled
    }
}

private val KeyEvent.isVolumeUp: Boolean?
    get() = when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP -> true
        KeyEvent.KEYCODE_VOLUME_DOWN -> false
        else -> null
    }

private val KeyEvent.playerKey: String?
    get() = when {
        isCtrlPressed || isAltPressed || isMetaPressed -> null
        keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> PlayerKeys.LEFT
        keyCode == KeyEvent.KEYCODE_DPAD_RIGHT -> PlayerKeys.RIGHT
        keyCode == KeyEvent.KEYCODE_DPAD_UP -> PlayerKeys.UP
        keyCode == KeyEvent.KEYCODE_DPAD_DOWN -> PlayerKeys.DOWN
        keyCode == KeyEvent.KEYCODE_ESCAPE -> PlayerKeys.ESCAPE
        else -> unicodeChar.takeIf { it > 0 }?.toChar()?.toString()
    }
