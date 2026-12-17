package studio.gooofy.arclight.features.playback

import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.PlaybackEvent
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.model.Conversion
import studio.gooofy.arclight.core.model.TranscodeRequest
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.core.testing.testStream
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackRepository
import kotlin.test.Test
import kotlin.test.assertEquals

class DefaultPlaybackRepositoryTest {
    private val session = testSession()
    private val sources = TestSources(session)
    private val repository = DefaultPlaybackRepository(sources.access, sources.serverNetwork)

    @Test
    fun fetchesEndpointsOnlyForTextSubtitles() = runTest {
        val version = testVersion(
            streams = listOf(
                testStream(0, StreamType.Video, "hevc"),
                testStream(2, StreamType.Subtitle, "srt", isTextSubtitle = true),
                testStream(3, StreamType.Subtitle, "pgssub"),
            ),
        )

        val endpoints = repository.subtitleEndpoints(session.sourceId, testItem(versions = listOf(version)), version)

        assertEquals(setOf(2), endpoints.keys)
        assertEquals("subtitles/2", endpoints.getValue(2).url)
    }

    @Test
    fun forwardsTranscodeLifecycleToTheServer() = runTest {
        val item = testItem()
        val request = TranscodeRequest("play", Conversion(maxBitrate = 4_000_000, maxHeight = 720), audioStreamIndex = 1)

        val endpoint = repository.transcodeEndpoint(session.sourceId, item, item.versions.first(), request)
        repository.stopTranscode(session.sourceId, "play")

        assertEquals("transcode/4000000/1", endpoint.url)
        assertEquals(listOf(request), sources.connector.transcodeRequests)
        assertEquals(listOf("play"), sources.connector.stoppedTranscodes)
    }

    @Test
    fun reportsPlaybackToTheItemsServer() = runTest {
        val item = testItem()
        val report = PlaybackReport(PlaybackEvent.Started, "play", ItemId("item"), item.versions.first().id, 0.0, isPaused = false, isTranscoded = false)

        repository.reportPlayback(session.sourceId, report)

        assertEquals(listOf(session.sourceId to report), sources.connector.reports)
    }
}
