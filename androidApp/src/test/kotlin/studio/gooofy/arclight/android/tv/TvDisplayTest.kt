package studio.gooofy.arclight.android.tv

import kotlin.test.Test
import kotlin.test.assertEquals

class TvDisplayTest {
    private val hdmi = listOf(60f, 59.94f, 50f, 30f, 29.97f, 25f, 24f, 23.976f)

    @Test
    fun picksTheExactRateOrTheClosestMultiple() {
        assertEquals(23.976f, matchingRefreshRate(23.976025, 60f, hdmi))
        assertEquals(24f, matchingRefreshRate(24.0, 60f, hdmi))
        assertEquals(50f, matchingRefreshRate(25.0, 60f, hdmi))
        assertEquals(59.94f, matchingRefreshRate(29.97, 60f, hdmi))
        assertEquals(60f, matchingRefreshRate(30.0, 60f, hdmi))
    }

    @Test
    fun acceptsANearlyEqualRateWhenTheExactOneIsMissing() {
        assertEquals(24f, matchingRefreshRate(23.976, 60f, listOf(60f, 50f, 24f)))
        assertEquals(120f, matchingRefreshRate(23.976, 60f, listOf(60f, 120f)))
    }

    @Test
    fun leavesTheTvAloneWhenNothingFits() {
        assertEquals(null, matchingRefreshRate(23.976, 60f, listOf(60f)))
        assertEquals(null, matchingRefreshRate(17.3, 60f, hdmi))
    }
}
