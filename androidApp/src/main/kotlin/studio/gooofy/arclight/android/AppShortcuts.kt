package studio.gooofy.arclight.android

import android.view.KeyEvent
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import studio.gooofy.arclight.features.settings.presentation.AppShortcut

@Composable
fun AppShortcuts(isAvailable: (AppShortcut) -> Boolean, onShortcut: (AppShortcut) -> Unit) {
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    OnKeyDown { event ->
        val shortcut = event.appShortcut
        when {
            shortcut == null || event.repeatCount > 0 -> false
            shortcut == AppShortcut.Back -> {
                if (back?.hasEnabledCallbacks() == true) back.onBackPressed()
                true
            }
            isAvailable(shortcut) -> {
                onShortcut(shortcut)
                true
            }
            else -> false
        }
    }
}

private val KeyEvent.appShortcut: AppShortcut?
    get() = when {
        keyCode == KeyEvent.KEYCODE_ESCAPE && hasNoModifiers() -> AppShortcut.Back
        isCtrlPressed && !isAltPressed -> getUnicodeChar(0).takeIf { it > 0 }?.let { AppShortcut.of(it.toChar().toString()) }
        else -> null
    }
