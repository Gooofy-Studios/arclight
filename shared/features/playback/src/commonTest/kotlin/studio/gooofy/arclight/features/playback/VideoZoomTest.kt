package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.features.playback.presentation.VideoZoom
import kotlin.test.Test
import kotlin.test.assertEquals

class VideoZoomTest {
    @Test
    fun zoomStaysBetweenOneAndFiveTimes() {
        assertEquals(5.0, VideoZoom.None.scaled(10.0).scale)
        assertEquals(1.0, VideoZoom(2.0).scaled(0.1).scale)
        assertEquals(3.0, VideoZoom(2.0).scaled(1.5).scale)
    }

    @Test
    fun aPinchEndingNearFullSizeSnapsBack() {
        assertEquals(VideoZoom.None, VideoZoom(1.03).settled())
        assertEquals(VideoZoom(1.2), VideoZoom(1.2).settled())
        assertEquals("2.5x", VideoZoom(2.46).label)
    }
}
