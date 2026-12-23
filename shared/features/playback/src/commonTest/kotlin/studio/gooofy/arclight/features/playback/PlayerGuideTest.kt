package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.features.playback.domain.HoldSpeed
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings
import studio.gooofy.arclight.features.playback.presentation.ControlHint
import studio.gooofy.arclight.features.playback.presentation.PlayerGuide
import studio.gooofy.arclight.features.playback.presentation.PlayerKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlayerGuideTest {
    @Test
    fun keysThatDoTheSameThingShareARow() {
        assertTrue(ControlHint("Play or pause", "Space or K") in PlayerGuide.keys)
        assertTrue(ControlHint("Skip back", "← or J") in PlayerGuide.keys)
    }

    @Test
    fun everyKeyIsListed() {
        val listed = PlayerGuide.keys.flatMap { it.control.split(" or ") }
        val letters = PlayerKeys.all.map { it.key }.filter { key -> key.single().isLetter() }
        assertTrue(listed.containsAll(letters.map { it.uppercase() }))
    }

    @Test
    fun gesturesThatAreOffAreLeftOut() {
        val controls = PlayerControlSettings(doubleTapSkips = false, swipeAdjusts = false, swipeSeeks = false, holdSpeed = HoldSpeed.Off)
        assertEquals(listOf("Tap", "Pinch quickly", "Pinch slowly"), PlayerGuide.gestures(controls).map { it.control })
    }

    @Test
    fun gesturesUseTheChosenSkipLengthAndSpeed() {
        val titles = PlayerGuide.gestures(PlayerControlSettings(skipSeconds = 30, holdSpeed = HoldSpeed.Triple)).map { it.title }
        assertTrue("Skip 30 seconds" in titles)
        assertTrue("Play at 3x" in titles)
    }
}
