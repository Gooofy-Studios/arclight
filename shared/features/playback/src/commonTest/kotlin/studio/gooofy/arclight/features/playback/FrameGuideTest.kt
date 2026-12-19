package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.features.playback.domain.FrameGuide
import studio.gooofy.arclight.features.playback.domain.FrameSize
import kotlin.test.Test
import kotlin.test.assertEquals

class FrameGuideTest {
    @Test
    fun narrowerFormatsFillTheHeightOfAWideScreen() {
        assertEquals(FrameSize(720.0, 540.0), FrameGuide.Academy.fittedIn(1200.0, 540.0))
    }

    @Test
    fun widerFormatsFillTheWidthOfANarrowerScreen() {
        assertEquals(FrameSize(1195.0, 1195.0 / 2.39), FrameGuide.Scope.fittedIn(1195.0, 834.0))
    }

    @Test
    fun anEmptyScreenFitsNothing() {
        assertEquals(FrameSize(0.0, 0.0), FrameGuide.Widescreen.fittedIn(0.0, 400.0))
    }

    @Test
    fun guidesGoFromNarrowestToWidest() {
        assertEquals(FrameGuide.entries.sortedBy { it.ratio }, FrameGuide.entries)
    }
}
