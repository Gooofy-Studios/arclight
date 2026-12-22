package studio.gooofy.arclight.android

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf

class KeyboardInput {
    private val handlers = mutableListOf<(KeyEvent) -> Boolean>()
    private val handledKeys = mutableSetOf<Int>()

    fun dispatch(event: KeyEvent): Boolean = when (event.action) {
        KeyEvent.ACTION_DOWN -> handlers.asReversed().any { it(event) }.also { if (it) handledKeys += event.keyCode }
        KeyEvent.ACTION_UP -> handledKeys.remove(event.keyCode)
        else -> false
    }

    fun add(handler: (KeyEvent) -> Boolean) {
        handlers += handler
    }

    fun remove(handler: (KeyEvent) -> Boolean) {
        handlers -= handler
    }
}

val LocalKeyboardInput = staticCompositionLocalOf { KeyboardInput() }

@Composable
fun OnKeyDown(handler: (KeyEvent) -> Boolean) {
    val input = LocalKeyboardInput.current
    val current by rememberUpdatedState(handler)
    DisposableEffect(input) {
        val registered: (KeyEvent) -> Boolean = { current(it) }
        input.add(registered)
        onDispose { input.remove(registered) }
    }
}
