package studio.gooofy.arclight.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect

object SplashHandoff {
    var landing by mutableStateOf<Rect?>(null)
    var isShowing by mutableStateOf(true)
        private set

    fun finish() {
        isShowing = false
    }
}
