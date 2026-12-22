package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings
import studio.gooofy.arclight.features.playback.presentation.SwipeZone
import kotlin.test.Test
import kotlin.test.assertEquals

class SwipeZoneTest {
    private val everything = PlayerControlSettings()

    @Test
    fun eachGestureOwnsAThirdOfTheScreen() {
        assertEquals(SwipeZone.Volume, vertical(0.32, everything))
        assertEquals(SwipeZone.Seek, sideways(0.34, everything))
        assertEquals(SwipeZone.Seek, sideways(0.66, everything))
        assertEquals(SwipeZone.Brightness, vertical(0.68, everything))
    }

    @Test
    fun swipesInTheWrongDirectionForTheirThirdDoNothing() {
        assertEquals(null, sideways(0.1, everything))
        assertEquals(null, vertical(0.5, everything))
        assertEquals(null, sideways(0.9, everything))
    }

    @Test
    fun volumeAndBrightnessSplitTheScreenWhenSeekingIsOff() {
        val controls = everything.copy(swipeSeeks = false)
        assertEquals(SwipeZone.Volume, vertical(0.49, controls))
        assertEquals(SwipeZone.Brightness, vertical(0.51, controls))
        assertEquals(null, sideways(0.5, controls))
    }

    @Test
    fun seekingTakesTheWholeScreenWhenItIsTheOnlySwipe() {
        val controls = everything.copy(swipeAdjusts = false)
        assertEquals(SwipeZone.Seek, sideways(0.0, controls))
        assertEquals(SwipeZone.Seek, sideways(1.0, controls))
    }

    @Test
    fun nothingHappensWithBothSwipesOff() {
        assertEquals(null, vertical(0.5, everything.copy(swipeAdjusts = false, swipeSeeks = false)))
    }

    private fun vertical(start: Double, controls: PlayerControlSettings) = SwipeZone.of(start, dx = 2.0, dy = -30.0, controls)

    private fun sideways(start: Double, controls: PlayerControlSettings) = SwipeZone.of(start, dx = 30.0, dy = 2.0, controls)
}
