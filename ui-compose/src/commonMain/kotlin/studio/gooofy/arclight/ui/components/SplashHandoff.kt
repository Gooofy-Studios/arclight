package studio.gooofy.arclight.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect

object SplashHandoff {
    var landing by mutableStateOf<Rect?>(null)
    var isShowing by mutableStateOf(true)
        private set
    var isHomeRaised by mutableStateOf(false)
        private set

    fun raiseHome() {
        isHomeRaised = true
    }

    fun finish() {
        isShowing = false
    }
}
