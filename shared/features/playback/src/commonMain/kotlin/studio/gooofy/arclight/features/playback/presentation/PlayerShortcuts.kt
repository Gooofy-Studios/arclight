package studio.gooofy.arclight.features.playback.presentation

sealed interface PlayerShortcut {
    data object PlayPause : PlayerShortcut
    data class Skip(val isForward: Boolean) : PlayerShortcut
    data class Volume(val isUp: Boolean) : PlayerShortcut
    data object Mute : PlayerShortcut
    data object Subtitles : PlayerShortcut
    data object AcceptPrompt : PlayerShortcut
    data class Speed(val isFaster: Boolean) : PlayerShortcut
    data object CycleFit : PlayerShortcut
    data object NextItem : PlayerShortcut
    data object PreviousItem : PlayerShortcut
    data class Jump(val fraction: Double) : PlayerShortcut
    data object Back : PlayerShortcut
}

data class PlayerKey(val key: String, val shortcut: PlayerShortcut, val title: String? = null) {
    val repeats: Boolean get() = shortcut is PlayerShortcut.Skip || shortcut is PlayerShortcut.Volume
}

object PlayerKeys {
    const val LEFT = "←"
    const val RIGHT = "→"
    const val UP = "↑"
    const val DOWN = "↓"
    const val ESCAPE = "\u001B"
    const val VOLUME_STEP = 0.1

    val all: List<PlayerKey> = listOf(
        PlayerKey(" ", PlayerShortcut.PlayPause, "Play or pause"),
        PlayerKey("k", PlayerShortcut.PlayPause),
        PlayerKey(LEFT, PlayerShortcut.Skip(isForward = false), "Skip back"),
        PlayerKey(RIGHT, PlayerShortcut.Skip(isForward = true), "Skip forward"),
        PlayerKey("j", PlayerShortcut.Skip(isForward = false)),
        PlayerKey("l", PlayerShortcut.Skip(isForward = true)),
        PlayerKey(UP, PlayerShortcut.Volume(isUp = true), "Volume up"),
        PlayerKey(DOWN, PlayerShortcut.Volume(isUp = false), "Volume down"),
        PlayerKey("m", PlayerShortcut.Mute, "Mute"),
        PlayerKey("c", PlayerShortcut.Subtitles, "Subtitles on or off"),
        PlayerKey("s", PlayerShortcut.AcceptPrompt, "Skip intro or credits"),
        PlayerKey("<", PlayerShortcut.Speed(isFaster = false), "Slower"),
        PlayerKey(">", PlayerShortcut.Speed(isFaster = true), "Faster"),
        PlayerKey("f", PlayerShortcut.CycleFit, "Fit, fill or stretch"),
        PlayerKey("n", PlayerShortcut.NextItem, "Next episode"),
        PlayerKey("p", PlayerShortcut.PreviousItem, "Previous episode"),
        PlayerKey(ESCAPE, PlayerShortcut.Back, "Close"),
    ) + (0..9).map { PlayerKey("$it", PlayerShortcut.Jump(it / 10.0)) }

    fun of(key: String): PlayerKey? = all.firstOrNull { it.key == key.lowercase() }
}
