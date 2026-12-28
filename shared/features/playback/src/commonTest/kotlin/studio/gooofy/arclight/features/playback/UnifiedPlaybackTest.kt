package studio.gooofy.arclight.features.playback

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.PlaybackEvent
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.model.withCopies
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.player.TitleCopyFinder
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.appleCapabilities
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.core.testing.testStream
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackPreferences
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackRepository
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.domain.PlaybackReporter
import studio.gooofy.arclight.features.playback.domain.PlannerTrackChoices
import studio.gooofy.arclight.features.playback.domain.VersionPick
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.PlayerViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UnifiedPlaybackTest {
    private val home = testSession("home", "Home")
    private val office = testSession("office", "Office")
    private val sources = TestSources(home, office)
    private val planner = PlaybackPlanner()

    @Test
    fun bestCopyPrefersOneThatPlaysDirectly() {
        val converted = copy("a", home.sourceId, width = 3840, audio = "truehd")
        val direct = copy("b", office.sourceId, width = 1920)

        assertEquals(direct, planner.bestCopy(listOf(converted, direct), appleCapabilities) { false })
    }

    @Test
    fun bestCopyPrefersHigherQualityWhenBothPlayDirectly() {
        val hd = copy("a", home.sourceId, width = 1920)
        val uhd = copy("b", office.sourceId, width = 3840)

        assertEquals(uhd, planner.bestCopy(listOf(hd, uhd), appleCapabilities) { false })
    }

    @Test
    fun bestCopyPrefersTheServerAtHomeWhenQualityMatches() {
        val away = copy("a", home.sourceId, width = 1920)
        val atHome = copy("b", office.sourceId, width = 1920)

        assertEquals(atHome, planner.bestCopy(listOf(away, atHome), appleCapabilities) { it.sourceId == office.sourceId })
    }

    @Test
    fun playsTheBestCopyFromTheFurthestPosition() = runViewModelTest {
        val requested = copy("item", home.sourceId, width = 1920, positionSeconds = 300.0)
        val better = copy("b", office.sourceId, width = 3840, positionSeconds = 1200.0)
        sources.connector.items[requested.id] = requested
        sources.connector.items[better.id] = better

        val ready = playerViewModel(FixedCopies(listOf(better))).ready()

        assertEquals(better.id, ready.plan.item.id)
        assertEquals("direct/b-version", ready.stream.endpoint.url)
        assertEquals(1200.0, ready.stream.startSeconds)
    }

    @Test
    fun aSlowServerDoesNotHoldUpPlaybackAndStillGetsTheProgress() = runViewModelTest {
        sources.connector.items[ItemId("item")] = copy("item", home.sourceId, width = 1920)
        val other = CompletableDeferred<List<MediaItem>>()
        val viewModel = playerViewModel(SlowCopies(other))

        assertEquals(ItemId("item"), viewModel.ready().plan.item.id)

        other.complete(listOf(copy("b", office.sourceId, width = 3840)))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(PlayerAction.Progressed(95.0, isPlaying = true))
        viewModel.clear()
        testScheduler.runCurrent()

        val stops = sources.connector.reports.filter { it.second.event == PlaybackEvent.Stopped }
        assertEquals(listOf(home.sourceId, office.sourceId), stops.map { it.first })
    }

    @Test
    fun playsTheChosenCopyWhenPickingIsOff() = runViewModelTest {
        val requested = copy("item", home.sourceId, width = 1920)
        sources.connector.items[requested.id] = requested

        val ready = playerViewModel(FixedCopies(listOf(copy("b", office.sourceId, width = 3840)), picksBestVersion = false)).ready()

        assertEquals(requested.id, ready.plan.item.id)
    }

    @Test
    fun stopPositionAndWatchedReachEveryCopy() = runViewModelTest {
        val requested = copy("item", home.sourceId, width = 3840).copy(runtimeSeconds = 100.0)
        sources.connector.items[requested.id] = requested
        val viewModel = playerViewModel(FixedCopies(listOf(copy("b", office.sourceId, width = 1920))))

        viewModel.onAction(PlayerAction.Progressed(95.0, isPlaying = true))
        viewModel.clear()
        testScheduler.runCurrent()

        val stops = sources.connector.reports.filter { it.second.event == PlaybackEvent.Stopped }
        assertEquals(listOf(home.sourceId to ItemId("item"), office.sourceId to ItemId("b")), stops.map { it.first to it.second.itemId })
        assertEquals(95.0, stops.last().second.positionSeconds)
        assertEquals(setOf(ItemId("item") to true, ItemId("b") to true), sources.connector.playedChanges.toSet())
    }

    @Test
    fun progressWhilePlayingStaysOnThePlayingServer() = runViewModelTest {
        sources.connector.items[ItemId("item")] = copy("item", home.sourceId, width = 3840)
        val viewModel = playerViewModel(FixedCopies(listOf(copy("b", office.sourceId, width = 1920))))

        viewModel.onAction(PlayerAction.Progressed(10.0, isPlaying = true))
        viewModel.onAction(PlayerAction.Progressed(20.0, isPlaying = false))
        testScheduler.runCurrent()

        assertEquals(setOf(home.sourceId), sources.connector.reports.map { it.first }.toSet())
        viewModel.clear()
    }

    private fun copy(id: String, sourceId: SourceId, width: Int, audio: String = "eac3", positionSeconds: Double = 0.0) = testItem(
        id,
        sourceId = sourceId,
        positionSeconds = positionSeconds,
        versions = listOf(testVersion("$id-version", streams = listOf(testStream(0, StreamType.Video, "hevc", width = width, height = width * 9 / 16), testStream(1, StreamType.Audio, audio)))),
    )

    @Test
    fun versionsFromEveryCopyAreListedBestFirst() {
        val planner = PlaybackPlanner { if (it == office.sourceId) "Office server" else "Home server" }
        val item = copy("item", home.sourceId, width = 1920).withCopies(listOf(copy("b", office.sourceId, width = 3840)))

        val choices = planner.choices(item, appleCapabilities, null, VersionPick(prefersBestCopy = true))!!

        assertEquals(listOf("4K", "1080p"), choices.versions.map { it.label })
        assertEquals(listOf("on Office server", "on Home server"), choices.versions.map { it.detail })
        assertEquals(listOf(true, false), choices.versions.map { it.isBest })
        assertEquals(office.sourceId, choices.selectedVersion?.sourceId)
    }

    @Test
    fun theDefaultStaysOnTheOpenedCopyWhenPickingIsOff() {
        val item = copy("item", home.sourceId, width = 1920).withCopies(listOf(copy("b", office.sourceId, width = 3840)))

        val choices = planner.choices(item, appleCapabilities, null, VersionPick(prefersBestCopy = false))!!

        assertEquals(home.sourceId, choices.selectedVersion?.sourceId)
    }

    @Test
    fun aRememberedVersionIsChosenNextTime() {
        val preferences = DefaultPlaybackPreferences(InMemoryPreferenceStore(), ClientInfo("Arclight", "1", "Test", "en"))
        val choices = PlannerTrackChoices(planner, preferences, FixedCopies(emptyList()))
        val item = copy("item", home.sourceId, width = 1920).copy(providerIds = mapOf("imdb" to "tt1"))
            .withCopies(listOf(copy("b", office.sourceId, width = 3840)))
        val homeVersion = choices.choices(item, appleCapabilities)!!.versions.last()

        choices.remember(item, homeVersion)
        val remembered = choices.choices(item, appleCapabilities)!!

        assertEquals(homeVersion, remembered.selectedVersion)
        assertTrue(remembered.isChosen && remembered.isRemembered)
    }

    @Test
    fun aVersionChosenOnTheDetailPageKeepsItsCopy() = runViewModelTest {
        sources.connector.items[ItemId("item")] = copy("item", home.sourceId, width = 1920)

        val ready = playerViewModel(FixedCopies(listOf(copy("b", office.sourceId, width = 3840))), PlaybackStart(keepsCopy = true)).ready()

        assertEquals(ItemId("item"), ready.plan.item.id)
    }

    @Test
    fun choosingAnotherServersVersionSwitchesToThatCopy() = runViewModelTest {
        val other = copy("b", office.sourceId, width = 3840)
        sources.connector.items[ItemId("item")] = copy("item", home.sourceId, width = 1920)
        sources.connector.items[other.id] = other
        val viewModel = playerViewModel(FixedCopies(listOf(other), picksBestVersion = false))
        viewModel.onAction(PlayerAction.Progressed(30.0, isPlaying = true))

        viewModel.onAction(PlayerAction.SelectVersion(viewModel.ready().plan.versions.first { it.sourceId == office.sourceId }))
        val ready = viewModel.state.filterIsInstance<PlayerState.Ready>().first { it.plan.item.id == other.id }
        assertEquals("direct/b-version", ready.stream.endpoint.url)
        assertEquals(30.0, ready.stream.startSeconds)
        viewModel.clear()
    }

    private fun TestScope.playerViewModel(copies: TitleCopyFinder, start: PlaybackStart = PlaybackStart()): PlayerViewModel {
        val repository = DefaultPlaybackRepository(sources.access, sources.serverNetwork)
        val preferences = DefaultPlaybackPreferences(InMemoryPreferenceStore(), ClientInfo("Arclight", "1", "Test", "en"))
        return PlayerViewModel(
            home.sourceId, ItemId("item"), start, appleCapabilities, false, repository, planner,
            PlaybackReporter(repository, backgroundScope), preferences, copyFinder = copies,
        ).also { testScheduler.advanceUntilIdle() }
    }

    private class SlowCopies(private val copies: Deferred<List<MediaItem>>) : TitleCopyFinder {
        override val picksBestVersion = true
        override suspend fun copiesOf(item: MediaItem): List<MediaItem> = copies.await()
    }

    private class FixedCopies(private val copies: List<MediaItem>, override val picksBestVersion: Boolean = true) : TitleCopyFinder {
        override suspend fun copiesOf(item: MediaItem): List<MediaItem> = copies
    }
}
