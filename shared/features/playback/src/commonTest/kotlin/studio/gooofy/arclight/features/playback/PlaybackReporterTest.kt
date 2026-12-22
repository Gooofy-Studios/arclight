package studio.gooofy.arclight.features.playback

import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.PlaybackEvent
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.LibraryChanges
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackRepository
import studio.gooofy.arclight.features.playback.domain.PlaybackReporter
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackReporterTest {
    private val session = testSession()
    private val sources = TestSources(session)
    private val libraryChanges = LibraryChanges()
    private val changed = mutableListOf<ItemId>()

    @Test
    fun theLibraryChangesOnceTheServerHasTheFinalPosition() = runTest {
        val answer = Job()
        sources.connector.answersAfter[session.sourceId] = answer
        val reporter = reporter()

        reporter.report(session.sourceId, report(PlaybackEvent.Stopped))
        runCurrent()
        assertEquals(emptyList(), changed)

        answer.complete()
        runCurrent()
        assertEquals(PlaybackEvent.Stopped, sources.connector.reports.single().second.event)
        assertEquals(listOf(ItemId("item")), changed)
    }

    @Test
    fun progressDoesNotChangeTheLibrary() = runTest {
        val reporter = reporter()

        reporter.report(session.sourceId, report(PlaybackEvent.Started))
        reporter.report(session.sourceId, report(PlaybackEvent.Progress))
        runCurrent()

        assertEquals(2, sources.connector.reports.size)
        assertEquals(emptyList(), changed)
    }

    @Test
    fun markingAsPlayedChangesTheLibrary() = runTest {
        reporter().markPlayed(session.sourceId, ItemId("item"))
        runCurrent()

        assertEquals(listOf(ItemId("item")), changed)
    }

    @Test
    fun aReportThatNeverArrivesChangesNothing() = runTest {
        sources.connector.failure = AppError.Unreachable

        reporter().report(session.sourceId, report(PlaybackEvent.Stopped))
        runCurrent()

        assertEquals(emptyList(), changed)
    }

    private fun TestScope.reporter(): PlaybackReporter {
        backgroundScope.launch { libraryChanges.items.collect(changed::add) }
        return PlaybackReporter(DefaultPlaybackRepository(sources.access, sources.serverNetwork), backgroundScope, libraryChanges).also { runCurrent() }
    }

    private fun report(event: PlaybackEvent) =
        PlaybackReport(event, "play", ItemId("item"), VersionId("version"), 60.0, isPaused = false, isTranscoded = false)
}
