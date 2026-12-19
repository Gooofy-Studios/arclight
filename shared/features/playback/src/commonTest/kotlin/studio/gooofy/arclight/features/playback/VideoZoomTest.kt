package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.features.playback.presentation.PinchChange
import studio.gooofy.arclight.features.playback.presentation.VideoZoom
import kotlin.test.Test
import kotlin.test.assertEquals

class VideoZoomTest {
    @Test
    fun zoomingKeepsThePointUnderTheFingersInPlace() {
        val zoom = VideoZoom.None.pinched(PinchChange(factor = 2.0, focusX = 100.0, focusY = 50.0, panX = 0.0, panY = 0.0), 1000.0, 500.0)

        assertEquals(VideoZoom(2.0, -100.0, -50.0), zoom)
    }

    @Test
    fun theVideoNeverMovesPastTheScreenEdges() {
        val zoom = VideoZoom(2.0).pinched(PinchChange(factor = 1.0, focusX = 0.0, focusY = 0.0, panX = 900.0, panY = -900.0), 1000.0, 500.0)

        assertEquals(VideoZoom(2.0, 500.0, -250.0), zoom)
    }

    @Test
    fun zoomStaysBetweenOneAndFiveTimes() {
        val change = PinchChange(factor = 10.0, focusX = 0.0, focusY = 0.0, panX = 0.0, panY = 0.0)

        assertEquals(5.0, VideoZoom.None.pinched(change, 1000.0, 500.0).scale)
        assertEquals(1.0, VideoZoom(2.0).pinched(change.copy(factor = 0.1), 1000.0, 500.0).scale)
    }

    @Test
    fun aPinchEndingNearFullSizeSnapsBack() {
        assertEquals(VideoZoom.None, VideoZoom(1.03, 4.0, 2.0).settled())
        assertEquals("2.5x", VideoZoom(2.46).label)
    }
}
