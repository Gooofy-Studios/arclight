package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.PlaybackEvent
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.features.playback.domain.ProgressTracker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class ProgressTrackerTest {
    private val time = TestTimeSource()
    private val tracker = ProgressTracker(ItemId("item"), VersionId("version"), "session", timeSource = time)

    @Test
    fun waitsForPlaybackBeforeStarting() {
        assertNull(tracker.update(0.0, isPlaying = false))
        assertEquals(PlaybackEvent.Started, tracker.update(0.0, isPlaying = true)?.event)
    }

    @Test
    fun reportsProgressEveryInterval() {
        tracker.update(0.0, isPlaying = true)
        time += 9.seconds
        assertNull(tracker.update(9.0, isPlaying = true))
        time += 1.seconds
        val report = tracker.update(10.0, isPlaying = true)
        assertEquals(PlaybackEvent.Progress, report?.event)
        assertEquals(10.0, report?.positionSeconds)
    }

    @Test
    fun reportsPauseImmediately() {
        tracker.update(0.0, isPlaying = true)
        val report = tracker.update(2.0, isPlaying = false)
        assertEquals(PlaybackEvent.Progress, report?.event)
        assertEquals(true, report?.isPaused)
    }

    @Test
    fun stopsWithLastPositionOnlyAfterStarting() {
        assertNull(tracker.stop())
        tracker.update(0.0, isPlaying = true)
        tracker.update(42.0, isPlaying = true)
        val report = tracker.stop()
        assertEquals(PlaybackEvent.Stopped, report?.event)
        assertEquals(42.0, report?.positionSeconds)
    }

    @Test
    fun switchingSessionStopsTheOldOneAndStartsTheNew() {
        tracker.update(10.0, isPlaying = true)

        val stopped = tracker.switchSession("next")
        val started = tracker.update(11.0, isPlaying = true)

        assertEquals(PlaybackEvent.Stopped to "session", stopped?.event to stopped?.sessionId)
        assertEquals(PlaybackEvent.Started to "next", started?.event to started?.sessionId)
    }
}
