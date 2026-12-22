package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.features.playback.presentation.PlaybackSpeed
import studio.gooofy.arclight.features.playback.presentation.PlayerKeys
import studio.gooofy.arclight.features.playback.presentation.PlayerShortcut
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerShortcutsTest {
    @Test
    fun everyKeyDoesOneThing() {
        assertEquals(PlayerKeys.all.size, PlayerKeys.all.map { it.key }.distinct().size)
    }

    @Test
    fun capitalLettersWorkToo() {
        assertEquals(PlayerShortcut.Mute, PlayerKeys.of("M")?.shortcut)
        assertEquals(null, PlayerKeys.of("z"))
    }

    @Test
    fun onlySkippingAndVolumeRepeatWhileHeld() {
        val repeating = PlayerKeys.all.filter { it.repeats }.map { it.key }.toSet()
        assertEquals(setOf(PlayerKeys.LEFT, PlayerKeys.RIGHT, "j", "l", PlayerKeys.UP, PlayerKeys.DOWN), repeating)
    }

    @Test
    fun digitsJumpInTenths() {
        assertEquals(PlayerShortcut.Jump(0.0), PlayerKeys.of("0")?.shortcut)
        assertEquals(PlayerShortcut.Jump(0.9), PlayerKeys.of("9")?.shortcut)
    }

    @Test
    fun speedStepsStopAtTheEnds() {
        assertEquals(1.25, PlaybackSpeed.stepped(1.0, isFaster = true))
        assertEquals(0.75, PlaybackSpeed.stepped(1.0, isFaster = false))
        assertEquals(2.0, PlaybackSpeed.stepped(2.0, isFaster = true))
        assertEquals(0.5, PlaybackSpeed.stepped(0.5, isFaster = false))
    }
}
