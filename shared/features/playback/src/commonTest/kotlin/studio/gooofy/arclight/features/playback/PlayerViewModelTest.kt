package studio.gooofy.arclight.features.playback

import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.MarkerKind
import studio.gooofy.arclight.core.model.MediaMarker
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.player.TrackSelection
import studio.gooofy.arclight.core.model.PlaybackEvent
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.model.TrickplayImages
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.appleCapabilities
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.core.testing.testStream
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackPreferences
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackRepository
import studio.gooofy.arclight.features.cast.domain.CastRemote
import studio.gooofy.arclight.features.cast.domain.DeviceCasting
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.domain.BufferSize
import studio.gooofy.arclight.features.playback.domain.CastProtocol
import studio.gooofy.arclight.features.playback.domain.CastReceiver
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.domain.PlaybackReporter
import studio.gooofy.arclight.features.playback.domain.SubtitleBackground
import studio.gooofy.arclight.features.playback.domain.SubtitlePosition
import studio.gooofy.arclight.features.playback.domain.SubtitleSize
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
import studio.gooofy.arclight.features.playback.domain.SyncOffsets
import studio.gooofy.arclight.features.playback.domain.SyncTarget
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.PlayerViewModel
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.player.WatchHistory
import kotlin.test.Test
import studio.gooofy.arclight.core.model.LocalSubnet
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

internal fun TestScope.playerViewModel(
    sources: TestSources,
    preferences: DefaultPlaybackPreferences,
    start: PlaybackStart = PlaybackStart(),
    isOnMobileData: Boolean = false,
    casting: DeviceCasting = DeviceCasting.None,
    remote: CastRemote = CastRemote.None,
    history: WatchHistory = WatchHistory.None,
    settles: Boolean = true,
): PlayerViewModel {
    val repository = DefaultPlaybackRepository(sources.access, sources.serverNetwork)
    val reporter = PlaybackReporter(repository, backgroundScope)
    val sourceId = sources.sessionStore.sessions.value.first().sourceId
    return PlayerViewModel(sourceId, ItemId("item"), start, appleCapabilities, isOnMobileData, repository, PlaybackPlanner(), reporter, preferences, casting, remote, history = history)
        .also { if (settles) testScheduler.advanceUntilIdle() }
}

internal fun PlayerViewModel.ready() = assertIs<PlayerState.Ready>(state.value)

class PlayerViewModelTest {
    private val session = testSession()
    private val sources = TestSources(session).apply {
        connector.item = testItem(
            positionSeconds = 42.0,
            versions = listOf(
                testVersion(
                    streams = listOf(
                        testStream(0, StreamType.Video, "hevc"),
                        testStream(1, StreamType.Audio, "eac3"),
                        testStream(2, StreamType.Audio, "ac3", isDefault = false),
                        testStream(3, StreamType.Subtitle, "srt", isForced = true, isTextSubtitle = true),
                        testStream(4, StreamType.Subtitle, "pgssub"),
                    ),
                ),
            ),
        )
        connector.subtitleText = "1\n00:00:01,000 --> 00:00:02,000\nHello\n"
    }

    @Test
    fun directPlaysFromTheResumePosition() = runViewModelTest {
        val stream = playerViewModel().ready().stream

        assertEquals("direct/version", stream.endpoint.url)
        assertTrue(stream.quality.isOriginal)
        assertEquals(42.0, stream.startSeconds)
        assertEquals(1, stream.audioStreamIndex)
    }

    @Test
    fun itemWithoutVersionsFails() = runViewModelTest {
        sources.connector.item = testItem(versions = emptyList())

        assertEquals(PlayerState.Failed(AppError.Unexpected("No playable version")), playerViewModel().state.value)
    }

    @Test
    fun serverErrorFails() = runViewModelTest {
        sources.connector.failure = AppError.Unreachable

        assertEquals(PlayerState.Failed(AppError.Unreachable), playerViewModel().state.value)
    }

    @Test
    fun loadsForcedSubtitlesOnStart() = runViewModelTest {
        val subtitles = playerViewModel().ready().subtitles

        assertEquals(3, subtitles.streamIndex)
        assertEquals("Hello", subtitles.textAt(1.5))
    }

    @Test
    fun turningSubtitlesOffClearsCues() = runViewModelTest {
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.SelectSubtitle(null))

        assertEquals(null, viewModel.ready().subtitles.textAt(1.5))
    }

    @Test
    fun lowerQualityConvertsFromTheCurrentPosition() = runViewModelTest {
        val viewModel = playerViewModel()
        val converted = viewModel.ready().plan.qualities[1]

        viewModel.onAction(PlayerAction.Progressed(30.0, isPlaying = true))
        viewModel.onAction(PlayerAction.SelectQuality(converted))
        testScheduler.advanceUntilIdle()

        val stream = viewModel.ready().stream
        assertEquals(converted, stream.quality)
        assertEquals(30.0, stream.startSeconds)
        assertEquals(converted.maxBitrate, sources.connector.transcodeRequests.single().conversion.maxBitrate)
        assertTrue(sources.connector.stoppedTranscodes.isEmpty())
    }

    @Test
    fun switchingConvertedQualityStopsThePreviousConversion() = runViewModelTest {
        val viewModel = playerViewModel()
        val (_, first, second) = viewModel.ready().plan.qualities

        viewModel.onAction(PlayerAction.SelectQuality(first))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(PlayerAction.SelectQuality(second))
        testScheduler.advanceUntilIdle()

        val (firstRequest, secondRequest) = sources.connector.transcodeRequests
        assertEquals(second, viewModel.ready().stream.quality)
        assertEquals(listOf(firstRequest.playSessionId), sources.connector.stoppedTranscodes)
        assertNotEquals(firstRequest.playSessionId, secondRequest.playSessionId)
    }

    @Test
    fun switchingStreamsMovesReportsToTheNewSession() = runViewModelTest {
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.Progressed(42.0, isPlaying = true))

        viewModel.onAction(PlayerAction.SelectQuality(viewModel.ready().plan.qualities[1]))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(PlayerAction.Progressed(43.0, isPlaying = true))
        testScheduler.runCurrent()

        val reports = sources.connector.reports.map { it.second }
        val newSession = sources.connector.transcodeRequests.single().playSessionId
        assertEquals(listOf(PlaybackEvent.Started, PlaybackEvent.Stopped, PlaybackEvent.Started), reports.map { it.event })
        assertEquals(reports[0].sessionId, reports[1].sessionId)
        assertEquals(newSession, reports[2].sessionId)
    }

    @Test
    fun extrasStartAtTheBeginningAndNeverReport() = runViewModelTest {
        sources.connector.item = sources.connector.item.copy(runtimeSeconds = 100.0)
        val viewModel = playerViewModel(PlaybackStart(isExtra = true))

        viewModel.onAction(PlayerAction.Progressed(95.0, isPlaying = true))
        testScheduler.runCurrent()

        assertEquals(0.0, viewModel.ready().stream.startSeconds)
        assertTrue(sources.connector.reports.isEmpty())
        assertTrue(sources.connector.playedChanges.isEmpty())
    }

    @Test
    fun audioSwitchOnDirectPlayStaysLocal() = runViewModelTest {
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.SelectAudio(2))
        testScheduler.advanceUntilIdle()

        assertEquals(2, viewModel.ready().stream.audioStreamIndex)
        assertEquals("direct/version", viewModel.ready().stream.endpoint.url)
        assertTrue(sources.connector.transcodeRequests.isEmpty())
    }

    @Test
    fun audioSwitchOnConvertedStreamRequestsNewConversion() = runViewModelTest {
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.SelectQuality(viewModel.ready().plan.qualities[1]))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(PlayerAction.SelectAudio(2))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(1, 2), sources.connector.transcodeRequests.map { it.audioStreamIndex })
        assertEquals(2, viewModel.ready().stream.audioStreamIndex)
    }

    @Test
    fun reportsStartPauseAndStopToTheServer() = runViewModelTest {
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.Progressed(42.0, isPlaying = true))
        viewModel.onAction(PlayerAction.Progressed(50.0, isPlaying = false))
        viewModel.clear()
        testScheduler.runCurrent()

        val reports = sources.connector.reports.map { it.second }
        assertEquals(listOf(PlaybackEvent.Started, PlaybackEvent.Progress, PlaybackEvent.Stopped), reports.map { it.event })
        assertEquals(listOf(42.0, 50.0, 50.0), reports.map { it.positionSeconds })
        assertEquals(listOf(false, true, true), reports.map { it.isPaused })
    }

    @Test
    fun reportsConvertedPlayback() = runViewModelTest {
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.SelectQuality(viewModel.ready().plan.qualities[1]))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(PlayerAction.Progressed(42.0, isPlaying = true))
        testScheduler.runCurrent()

        assertTrue(sources.connector.reports.single().second.isTranscoded)
    }

    @Test
    fun startsWithTheAudioLanguageFromSettings() = runViewModelTest {
        sources.connector.item = testItem(
            versions = listOf(
                testVersion(
                    streams = listOf(
                        testStream(0, StreamType.Video, "hevc"),
                        testStream(1, StreamType.Audio, "eac3", language = "eng"),
                        testStream(2, StreamType.Audio, "eac3", language = "fre", isDefault = false),
                    ),
                ),
            ),
        )
        preferences.setAudioLanguage(AudioLanguage.find("fr"))

        assertEquals(2, playerViewModel().ready().stream.audioStreamIndex)
    }

    @Test
    fun switchingVersionKeepsThePosition() = runViewModelTest {
        val other = testVersion("director", name = "Director's Cut")
        sources.connector.item = sources.connector.item.copy(versions = sources.connector.item.versions + other)
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.Progressed(30.0, isPlaying = true))

        viewModel.onAction(PlayerAction.SelectVersion(viewModel.ready().plan.versions.first { it.id == other.id }))
        testScheduler.advanceUntilIdle()
        testScheduler.runCurrent()

        val ready = viewModel.ready()
        assertEquals(other, ready.plan.version)
        assertEquals(30.0, ready.stream.startSeconds)
        assertEquals(listOf(PlaybackEvent.Started, PlaybackEvent.Stopped), sources.connector.reports.map { it.second.event })
    }

    private val preferences = DefaultPlaybackPreferences(InMemoryPreferenceStore(), ClientInfo("Arclight", "1", "Test", "en"))

    @Test
    fun startsWithTheChosenTracksFromTheBeginning() = runViewModelTest {
        val selection = TrackSelection(VersionId("version"), audioStreamIndex = 2, subtitleStreamIndex = null)

        val ready = playerViewModel(PlaybackStart(selection, fromBeginning = true)).ready()

        assertEquals(0.0, ready.stream.startSeconds)
        assertEquals(2, ready.stream.audioStreamIndex)
        assertEquals(null, ready.subtitles.streamIndex)
    }

    @Test
    fun marksWatchedOnceTheThresholdIsReached() = runViewModelTest {
        sources.connector.item = sources.connector.item.copy(runtimeSeconds = 100.0)
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.Progressed(89.0, isPlaying = true))
        viewModel.onAction(PlayerAction.Progressed(90.0, isPlaying = true))
        viewModel.onAction(PlayerAction.Progressed(95.0, isPlaying = true))
        testScheduler.runCurrent()

        assertEquals(listOf(ItemId("item") to true), sources.connector.playedChanges)
    }

    @Test
    fun aFinishedTitleReachesTheWatchHistoryOnce() = runViewModelTest {
        sources.connector.item = sources.connector.item.copy(runtimeSeconds = 100.0)
        val finished = mutableListOf<ItemId>()
        val history = object : WatchHistory by WatchHistory.None {
            override fun finished(item: MediaItem) {
                finished += item.id
            }
        }
        val viewModel = playerViewModel(sources, preferences, history = history)

        viewModel.onAction(PlayerAction.Progressed(95.0, isPlaying = true))
        viewModel.onAction(PlayerAction.Progressed(96.0, isPlaying = true))
        viewModel.clear()

        assertEquals(listOf(ItemId("item")), finished)
    }

    @Test
    fun marksWatchedWhenTheCreditsStart() = runViewModelTest {
        sources.connector.item = sources.connector.item.copy(runtimeSeconds = 100.0, details = MediaDetails(markers = listOf(MediaMarker(MarkerKind.Credits, 70.0, endSeconds = null))))
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.Progressed(71.0, isPlaying = true))
        testScheduler.runCurrent()

        assertEquals(listOf(ItemId("item") to true), sources.connector.playedChanges)
    }

    @Test
    fun marksWatchedAgainAfterTheStopReport() = runViewModelTest {
        sources.connector.item = sources.connector.item.copy(runtimeSeconds = 100.0)
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.Progressed(92.0, isPlaying = true))

        viewModel.clear()
        testScheduler.runCurrent()

        assertEquals(PlaybackEvent.Stopped, sources.connector.reports.last().second.event)
        assertEquals(2, sources.connector.playedChanges.size)
    }

    @Test
    fun theChosenSubtitleIsUsedNextTime() = runViewModelTest {
        playerViewModel().run {
            ready()
            onAction(PlayerAction.SelectSubtitle(4))
        }

        assertEquals(4, playerViewModel().ready().plan.subtitleStreamIndex)
    }

    @Test
    fun theSubtitleToggleBringsBackTheLastTrack() = runViewModelTest {
        val viewModel = playerViewModel()
        viewModel.ready()
        viewModel.onAction(PlayerAction.SelectSubtitle(4))
        assertEquals(null, viewModel.ready().subtitleToggle?.streamIndex)
        assertEquals("Subtitles off", viewModel.ready().subtitleToggle?.label)

        viewModel.onAction(PlayerAction.SelectSubtitle(null))

        assertEquals(4, viewModel.ready().subtitleToggle?.streamIndex)
    }

    @Test
    fun shiftsSubtitlesByTheSyncOffset() = runViewModelTest {
        val viewModel = playerViewModel()
        testScheduler.runCurrent()

        viewModel.onAction(PlayerAction.AdjustSync(SyncTarget.Subtitles, 5))

        val ready = viewModel.ready()
        assertEquals(emptyList(), ready.subtitleCuesAt(1.2).map { it.text })
        assertEquals(listOf("Hello"), ready.subtitleCuesAt(1.6).map { it.text })
    }

    @Test
    fun switchingVersionResetsOnlyTheSubtitleOffset() = runViewModelTest {
        val other = testVersion("director", name = "Director's Cut")
        sources.connector.item = sources.connector.item.copy(versions = sources.connector.item.versions + other)
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.AdjustSync(SyncTarget.Subtitles, 5))
        viewModel.onAction(PlayerAction.AdjustSync(SyncTarget.Audio, -2))

        viewModel.onAction(PlayerAction.SelectVersion(viewModel.ready().plan.versions.first { it.id == other.id }))
        testScheduler.advanceUntilIdle()

        assertEquals(SyncOffsets(audioSeconds = -0.2), viewModel.ready().sync)
    }

    @Test
    fun usesTheSavedSubtitleStyle() = runViewModelTest {
        val style = SubtitleStyle(size = SubtitleSize.Large)
        preferences.setSubtitleStyle(style)

        assertEquals(style, playerViewModel().ready().subtitleStyle)
    }

    @Test
    fun changingTheSubtitleStyleInThePlayerSavesItForEveryVideo() = runViewModelTest {
        val viewModel = playerViewModel()
        val style = SubtitleStyle(background = SubtitleBackground.Box, position = SubtitlePosition(15))

        viewModel.onAction(PlayerAction.UpdateSubtitleStyle(style))

        assertEquals(style, viewModel.ready().subtitleStyle)
        assertEquals(style, preferences.subtitleStyle.value)
    }

    @Test
    fun imageSubtitlesPlayDirectlyAreDrawnByThePlayer() = runViewModelTest {
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.SelectSubtitle(4))

        assertEquals(4, viewModel.ready().imageSubtitleStreamIndex)
        assertTrue(sources.connector.transcodeRequests.isEmpty())
    }

    @Test
    fun imageSubtitlesAreBurnedIntoConvertedStreams() = runViewModelTest {
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.SelectQuality(viewModel.ready().plan.qualities[1]))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(PlayerAction.SelectSubtitle(4))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(PlayerAction.SelectSubtitle(3))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(null, 4, null), sources.connector.transcodeRequests.map { it.burnedSubtitleIndex })
        assertEquals(null, viewModel.ready().imageSubtitleStreamIndex)
    }

    @Test
    fun originalQualityDrawsBurnedSubtitlesAgain() = runViewModelTest {
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.SelectSubtitle(4))
        viewModel.onAction(PlayerAction.SelectQuality(viewModel.ready().plan.qualities[1]))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(PlayerAction.SelectQuality(viewModel.ready().plan.qualities[0]))
        testScheduler.advanceUntilIdle()

        assertEquals(4, sources.connector.transcodeRequests.single().burnedSubtitleIndex)
        assertEquals(4, viewModel.ready().imageSubtitleStreamIndex)
    }

    @Test
    fun loadsTrickplayForTheVersion() = runViewModelTest {
        sources.connector.trickplayImages = TrickplayImages.Bif(bif(listOf(byteArrayOf(1), byteArrayOf(2))))

        assertEquals(2, playerViewModel().ready().trickplay?.frameCount)
    }

    @Test
    fun itemWithoutTrickplayHasNone() = runViewModelTest {
        assertEquals(null, playerViewModel().ready().trickplay)
    }

    @Test
    fun onTheServersNetworkTheWholeVideoDownloads() = runViewModelTest {
        preferences.setBufferSize(BufferSize.WholeVideo)

        val ready = playerViewModel().ready()

        assertEquals(BufferSize.WholeVideo, ready.bufferSize)
        assertFalse(ready.isAwayFromServer)
    }

    @Test
    fun awayFromTheServerAsksBeforePlaying() = runViewModelTest {
        preferences.setBufferSize(BufferSize.WholeVideo)
        leaveTheServersNetwork()

        val viewModel = playerViewModel()
        assertIs<PlayerState.AwayFromServer>(viewModel.state.value)

        viewModel.onAction(PlayerAction.PlayAwayFromServer(remindsAgain = true))
        assertEquals(BufferSize.Default, viewModel.ready().bufferSize)
        assertTrue(preferences.warnsAwayFromServer.value)
    }

    @Test
    fun decliningRemindersTurnsTheWarningOff() = runViewModelTest {
        leaveTheServersNetwork()

        playerViewModel().onAction(PlayerAction.PlayAwayFromServer(remindsAgain = false))

        assertFalse(preferences.warnsAwayFromServer.value)
    }

    @Test
    fun withoutTheWarningPlaybackStartsBeforeTheNetworkCheckEnds() = runViewModelTest {
        leaveTheServersNetwork()
        preferences.setWarnsAwayFromServer(false)
        sources.connector.localProbesHang = true

        val viewModel = playerViewModel(sources, preferences, settles = false)
        testScheduler.runCurrent()
        assertFalse(viewModel.ready().isAwayFromServer)

        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.ready().isAwayFromServer)
    }

    @Test
    fun mobileDataNeverLoadsTheWholeVideo() = runViewModelTest {
        preferences.setBufferSize(BufferSize.WholeVideo)
        preferences.setWarnsAwayFromServer(false)

        val ready = playerViewModel(isOnMobileData = true).ready()

        assertEquals(BufferSize.Default, ready.bufferSize)
        assertTrue(ready.isAwayFromServer)
    }

    @Test
    fun mobileDataAsksEvenWhenTheServerSaysItIsLocal() = runViewModelTest {
        assertIs<PlayerState.AwayFromServer>(playerViewModel(isOnMobileData = true).state.value)
    }

    @Test
    fun anUnknownServerPlaysWithoutAsking() = runViewModelTest {
        sources.localSubnet = LocalSubnet("10.0.0.7", 24)

        assertFalse(playerViewModel().ready().isAwayFromServer)
    }

    @Test
    fun castingTurnsSubtitlesOffAndContinuesFromTheCurrentPosition() = runViewModelTest {
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.Progressed(30.0, isPlaying = true))
        viewModel.onAction(PlayerAction.CastTo(livingRoom))
        testScheduler.advanceUntilIdle()

        val ready = viewModel.ready()
        assertEquals("Living Room", ready.castingTo)
        assertEquals(30.0, ready.stream.startSeconds)
        assertEquals(null, ready.subtitles.streamIndex)
        assertFalse(ready.allowsSubtitles)
        assertEquals(null, sources.connector.transcodeRequests.single().burnedSubtitleIndex)
    }

    @Test
    fun subtitlesCannotBeChosenWhileCasting() = runViewModelTest {
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.CastTo(livingRoom))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(PlayerAction.SelectSubtitle(4))
        testScheduler.advanceUntilIdle()

        assertEquals(null, viewModel.ready().subtitles.streamIndex)
        assertEquals(1, sources.connector.transcodeRequests.size)
    }

    @Test
    fun castingPlaysCompatibleFilesDirectly() = runViewModelTest {
        sources.connector.item = testItem(versions = listOf(castableVersion))
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.CastTo(livingRoom))
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.ready().stream.quality.isOriginal)
        assertTrue(sources.connector.transcodeRequests.isEmpty())
    }

    @Test
    fun choosingAnotherAudioTrackWhileCastingConverts() = runViewModelTest {
        sources.connector.item = testItem(versions = listOf(castableVersion))
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.CastTo(livingRoom))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(PlayerAction.SelectAudio(2))
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.ready().stream.quality.isOriginal)
        assertEquals(2, sources.connector.transcodeRequests.single().audioStreamIndex)
    }

    @Test
    fun airPlayKeepsTheOriginalVideoThroughTheServer() = runViewModelTest {
        sources.connector.item = testItem(versions = listOf(castableVersion))
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.CastTo(CastReceiver("Apple TV", CastProtocol.AirPlay)))
        testScheduler.advanceUntilIdle()

        assertTrue(sources.connector.transcodeRequests.single().conversion.copiesVideo)
        assertTrue(viewModel.ready().stream.copiesVideo)
    }

    @Test
    fun stoppingCastingReturnsToThisDevice() = runViewModelTest {
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.CastTo(livingRoom))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(PlayerAction.Progressed(50.0, isPlaying = true))

        viewModel.onAction(PlayerAction.CastTo(null))
        testScheduler.advanceUntilIdle()

        val ready = viewModel.ready()
        assertEquals(null, ready.castingTo)
        assertTrue(ready.stream.quality.isOriginal)
        assertEquals(50.0, ready.stream.startSeconds)
        assertEquals("Hello", ready.subtitles.textAt(1.5))
        assertEquals(listOf(sources.connector.transcodeRequests.single().playSessionId), sources.connector.stoppedTranscodes)
    }

    private fun leaveTheServersNetwork() {
        sources.sessionStore.saveSynced(session.copy(serverId = "server-1"))
        sources.localSubnet = LocalSubnet("10.0.0.7", 24)
    }

    private val livingRoom = CastReceiver("Living Room", CastProtocol.GoogleCast)

    private val castableVersion = testVersion(
        container = "mp4",
        streams = listOf(
            testStream(0, StreamType.Video, "h264", width = 1920, height = 1080),
            testStream(1, StreamType.Audio, "aac"),
            testStream(2, StreamType.Audio, "aac", isDefault = false),
            testStream(3, StreamType.Subtitle, "srt", isTextSubtitle = true),
        ),
    )

    private fun TestScope.playerViewModel(
        start: PlaybackStart = PlaybackStart(),
        isOnMobileData: Boolean = false,
    ): PlayerViewModel = playerViewModel(sources, preferences, start, isOnMobileData)

}
