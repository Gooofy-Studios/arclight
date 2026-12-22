package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.PlaybackEvent
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.VersionId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

class ProgressTracker(
    private val itemId: ItemId,
    private val versionId: VersionId,
    sessionId: String,
    private val durationSeconds: Double? = null,
    private val interval: Duration = 10.seconds,
    private val timeSource: TimeSource = TimeSource.Monotonic,
) {
    private var sessionId = sessionId
    private var lastReport: TimeMark? = null
    private var positionSeconds = 0.0
    var isTranscoded = false
    private var isPlaying = false

    fun update(positionSeconds: Double, isPlaying: Boolean): PlaybackReport? {
        val playStateChanged = isPlaying != this.isPlaying
        this.positionSeconds = positionSeconds
        this.isPlaying = isPlaying
        return nextEvent(playStateChanged)?.let(::report)
    }

    fun stop(): PlaybackReport? = lastReport?.let { report(PlaybackEvent.Stopped) }

    fun switchSession(sessionId: String): PlaybackReport? = stop().also {
        this.sessionId = sessionId
        lastReport = null
    }

    private fun nextEvent(playStateChanged: Boolean): PlaybackEvent? {
        val lastReport = lastReport ?: return PlaybackEvent.Started.takeIf { isPlaying }
        return PlaybackEvent.Progress.takeIf { playStateChanged || lastReport.elapsedNow() >= interval }
    }

    private fun report(event: PlaybackEvent): PlaybackReport {
        lastReport = timeSource.markNow()
        return PlaybackReport(event, sessionId, itemId, versionId, positionSeconds, isPaused = !isPlaying, isTranscoded, durationSeconds)
    }
}
