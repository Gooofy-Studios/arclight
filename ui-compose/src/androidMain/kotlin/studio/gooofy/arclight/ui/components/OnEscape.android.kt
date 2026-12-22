package studio.gooofy.arclight.ui.components

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat

@Composable
internal actual fun OnEscape(onEscape: () -> Unit) {
    val view = LocalView.current
    val current by rememberUpdatedState(onEscape)
    DisposableEffect(view) {
        val listener = ViewCompat.OnUnhandledKeyEventListenerCompat { _, event ->
            val isEscape = event.keyCode == KeyEvent.KEYCODE_ESCAPE
            if (isEscape && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) current()
            isEscape
        }
        ViewCompat.addOnUnhandledKeyEventListener(view, listener)
        onDispose { ViewCompat.removeOnUnhandledKeyEventListener(view, listener) }
    }
}
