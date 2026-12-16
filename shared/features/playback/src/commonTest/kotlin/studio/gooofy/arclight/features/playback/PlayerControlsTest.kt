package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.features.playback.presentation.PlaybackSpeed
import studio.gooofy.arclight.features.playback.presentation.SwipeSeek
import studio.gooofy.arclight.features.playback.presentation.TransferRate
import studio.gooofy.arclight.features.playback.presentation.VideoFit
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerControlsTest {
    @Test
    fun fitButtonCyclesThroughEveryMode() {
        assertEquals(VideoFit.Fill, VideoFit.Fit.next)
        assertEquals(VideoFit.Stretch, VideoFit.Fill.next)
        assertEquals(VideoFit.Fit, VideoFit.Stretch.next)
    }

    @Test
    fun pinchSwitchesBetweenFitAndFill() {
        assertEquals(VideoFit.Fill, VideoFit.Stretch.pinched(zoomsIn = true))
        assertEquals(VideoFit.Fit, VideoFit.Fill.pinched(zoomsIn = false))
    }

    @Test
    fun speedLabelsDropTrailingZeros() {
        assertEquals("Normal", PlaybackSpeed.label(1.0))
        assertEquals("1x", PlaybackSpeed.shortLabel(1.0))
        assertEquals("1.25x", PlaybackSpeed.label(1.25))
        assertEquals("2x", PlaybackSpeed.label(2.0))
    }

    @Test
    fun transferRateUsesTheLargestFittingUnit() {
        assertEquals("0 B/s", TransferRate.label(0.0))
        assertEquals("46 KB/s", TransferRate.label(46_200.0))
        assertEquals("2.4 MB/s", TransferRate.label(2_430_000.0))
    }

    @Test
    fun swipeSeekMovesThreeMinutesPerScreenWidthWithinTheVideo() {
        assertEquals(190.0, SwipeSeek.target(startSeconds = 100.0, widthFraction = 0.5, durationSeconds = 600.0))
        assertEquals(0.0, SwipeSeek.target(startSeconds = 30.0, widthFraction = -1.0, durationSeconds = 600.0))
        assertEquals(600.0, SwipeSeek.target(startSeconds = 590.0, widthFraction = 1.0, durationSeconds = 600.0))
    }

    @Test
    fun onlyClearlySidewaysSwipesSeek() {
        assertEquals(true, SwipeSeek.isSideways(dx = 30.0, dy = 10.0))
        assertEquals(false, SwipeSeek.isSideways(dx = 30.0, dy = 20.0))
        assertEquals(false, SwipeSeek.isSideways(dx = -5.0, dy = -40.0))
    }

    @Test
    fun swipeSeekLabelShowsTheSignedJump() {
        assertEquals("+1:05", SwipeSeek.deltaLabel(65.0))
        assertEquals("−0:09", SwipeSeek.deltaLabel(-9.2))
    }
}
