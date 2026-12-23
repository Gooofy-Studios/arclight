package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.features.playback.domain.HoldSpeed
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings

data class ControlHint(val title: String, val control: String)

object PlayerGuide {
    val keys: List<ControlHint> =
        PlayerKeys.all.mapNotNull { key -> key.title?.let { ControlHint(it, keyLabels(key.shortcut)) } } +
            ControlHint("Jump to 0–90%", "0–9")

    fun gestures(controls: PlayerControlSettings): List<ControlHint> = listOfNotNull(
        ControlHint("Show or hide the buttons", "Tap"),
        ControlHint("Skip ${controls.skipSeconds} seconds", "Double tap the left or right side").takeIf { controls.doubleTapSkips },
        ControlHint("Volume", "Swipe up or down on the left").takeIf { controls.swipeAdjusts },
        ControlHint("Brightness", "Swipe up or down on the right").takeIf { controls.swipeAdjusts },
        ControlHint("Seek", if (controls.swipeAdjusts) "Swipe sideways in the middle" else "Swipe sideways").takeIf { controls.swipeSeeks },
        ControlHint("Play at ${controls.holdSpeed.label}", "Touch and hold the right side").takeIf { controls.holdSpeed != HoldSpeed.Off },
        ControlHint("Fit, fill or stretch", "Pinch quickly"),
        ControlHint("Zoom freely", "Pinch slowly"),
    )

    private fun keyLabels(shortcut: PlayerShortcut): String =
        PlayerKeys.all.filter { it.shortcut == shortcut }.joinToString(" or ") { it.label }

    private val PlayerKey.label: String
        get() = when (key) {
            " " -> "Space"
            PlayerKeys.ESCAPE -> "Esc"
            else -> key.uppercase()
        }
}
