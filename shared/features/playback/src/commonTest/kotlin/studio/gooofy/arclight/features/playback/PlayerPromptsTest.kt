package studio.gooofy.arclight.features.playback

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.Chapter
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MarkerKind
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.MediaMarker
import studio.gooofy.arclight.core.model.PlaybackEvent
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.appleCapabilities
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackPreferences
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackRepository
import studio.gooofy.arclight.features.playback.domain.HoldSpeed
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings
import studio.gooofy.arclight.features.playback.domain.PlaybackReporter
import studio.gooofy.arclight.features.playback.domain.SkipMode
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerCommand
import studio.gooofy.arclight.features.playback.presentation.PlayerPrompt
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.PlayerViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertIsNot
import kotlin.test.assertNull

class PlayerPromptsTest {
    private val session = testSession()
    private val sources = TestSources(session)
    private val store = InMemoryPreferenceStore()
    private val client = ClientInfo("Arclight", "1", "Test", "en")
    private val preferences = DefaultPlaybackPreferences(store, client)
    private var pro = ProAccess.Unlocked

    @Test
    fun offersToSkipTheIntro() = runViewModelTest {
        sources.connector.item = episode("item")
        val viewModel = playerViewModel()
        val commands = recordCommands(viewModel)

        viewModel.onAction(PlayerAction.Progressed(65.0, isPlaying = true))
        assertEquals(PlayerPrompt.Skip(MarkerKind.Intro, 60.0, 90.0), viewModel.ready().prompt)

        viewModel.onAction(PlayerAction.Skip)
        testScheduler.runCurrent()
        assertEquals(listOf(PlayerCommand.Seek(90.0)), commands)
        assertNull(viewModel.ready().prompt)
    }

    @Test
    fun acceptingAPromptSkipsTheIntroAndDoesNothingOtherwise() = runViewModelTest {
        sources.connector.item = episode("item")
        val viewModel = playerViewModel()
        val commands = recordCommands(viewModel)

        viewModel.onAction(PlayerAction.AcceptPrompt)
        viewModel.onAction(PlayerAction.Progressed(65.0, isPlaying = true))
        viewModel.onAction(PlayerAction.AcceptPrompt)
        testScheduler.runCurrent()

        assertEquals(listOf(PlayerCommand.Seek(90.0)), commands)
    }

    @Test
    fun skipsTheIntroAutomaticallyOnce() = runViewModelTest {
        preferences.setIntroSkip(SkipMode.Auto)
        sources.connector.item = episode("item")
        val viewModel = playerViewModel()
        val commands = recordCommands(viewModel)

        viewModel.onAction(PlayerAction.Progressed(61.0, isPlaying = true))
        viewModel.onAction(PlayerAction.Progressed(62.0, isPlaying = true))
        testScheduler.runCurrent()

        assertEquals(listOf(PlayerCommand.Seek(90.0)), commands)
        assertNull(viewModel.ready().prompt)
    }

    @Test
    fun automaticSkipAsksWithoutPro() = runViewModelTest {
        preferences.setIntroSkip(SkipMode.Auto)
        pro = ProAccess.Locked
        sources.connector.item = episode("item")
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.Progressed(61.0, isPlaying = true))

        assertEquals(PlayerPrompt.Skip(MarkerKind.Intro, 60.0, 90.0), viewModel.ready().prompt)
    }

    @Test
    fun introSkipOffShowsNothing() = runViewModelTest {
        preferences.setIntroSkip(SkipMode.Off)
        sources.connector.item = episode("item")
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.Progressed(61.0, isPlaying = true))

        assertNull(viewModel.ready().prompt)
    }

    @Test
    fun upNextCountsDownAndPlaysTheNextEpisode() = runViewModelTest {
        withNextEpisode()
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.Progressed(1_250.0, isPlaying = true))
        assertEquals(PlayerPrompt.UpNext(episode("next"), 10), viewModel.ready().prompt)

        testScheduler.advanceTimeBy(10_001)
        testScheduler.advanceUntilIdle()

        val ready = viewModel.ready()
        assertEquals(ItemId("next"), ready.plan.item.id)
        assertEquals(0.0, ready.stream.startSeconds)
        assertNull(ready.prompt)
        assertEquals(PlaybackEvent.Stopped, sources.connector.reports.last().second.event)
    }

    @Test
    fun aPlaylistPlaysItsNextItemInsteadOfTheNextEpisode() = runViewModelTest {
        withNextEpisode()
        val movie = testItem("movie", runtimeSeconds = 7_200.0)
        sources.connector.items[movie.id] = movie
        sources.connector.playlists[ItemId("list")] = listOf(testItem("earlier"), episode("item"), testItem("folder", type = MediaItemType.Folder), movie)
        val viewModel = playerViewModel(PlaybackStart(playlistId = ItemId("list")))

        viewModel.onAction(PlayerAction.Progressed(1_250.0, isPlaying = true))
        assertEquals(PlayerPrompt.UpNext(movie, 10), viewModel.ready().prompt)

        viewModel.onAction(PlayerAction.PlayNext)
        testScheduler.advanceUntilIdle()
        assertEquals(movie.id, viewModel.ready().plan.item.id)
        viewModel.clear()
    }

    @Test
    fun theLastPlaylistItemOffersNothingNext() = runViewModelTest {
        withNextEpisode()
        sources.connector.playlists[ItemId("list")] = listOf(episode("item"))
        val viewModel = playerViewModel(PlaybackStart(playlistId = ItemId("list")))

        viewModel.onAction(PlayerAction.Progressed(1_250.0, isPlaying = true))

        assertIsNot<PlayerPrompt.UpNext>(viewModel.ready().prompt)
        viewModel.clear()
    }

    @Test
    fun countdownWaitsWhilePaused() = runViewModelTest {
        withNextEpisode()
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.Progressed(1_250.0, isPlaying = false))

        testScheduler.advanceTimeBy(30_000)

        assertEquals(PlayerPrompt.UpNext(episode("next"), 10), viewModel.ready().prompt)
        viewModel.clear()
    }

    @Test
    fun watchingTheCreditsKeepsTheEpisode() = runViewModelTest {
        withNextEpisode()
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.Progressed(1_250.0, isPlaying = true))

        viewModel.onAction(PlayerAction.DismissUpNext)
        viewModel.onAction(PlayerAction.Progressed(1_251.0, isPlaying = true))
        testScheduler.advanceUntilIdle()

        assertEquals(ItemId("item"), viewModel.ready().plan.item.id)
        assertNull(viewModel.ready().prompt)
    }

    @Test
    fun automaticCreditsSkipPlaysTheNextEpisodeRightAway() = runViewModelTest {
        preferences.setCreditsSkip(SkipMode.Auto)
        withNextEpisode()
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.Progressed(1_250.0, isPlaying = true))
        testScheduler.advanceUntilIdle()

        assertEquals(ItemId("next"), viewModel.ready().plan.item.id)
    }

    @Test
    fun asksIfStillWatchingAfterThreeAutoplayedEpisodes() = runViewModelTest {
        preferences.setCreditsSkip(SkipMode.Auto)
        val chain = listOf("item", "e2", "e3", "e4", "e5").map(::episode)
        chain.zipWithNext().forEach { (current, next) -> sources.connector.nextEpisodes[current.id] = next }
        chain.forEach { sources.connector.items[it.id] = it }
        val viewModel = playerViewModel()
        val commands = recordCommands(viewModel)

        repeat(4) {
            viewModel.onAction(PlayerAction.Progressed(1_250.0, isPlaying = true))
            testScheduler.advanceUntilIdle()
        }
        testScheduler.runCurrent()

        assertEquals(ItemId("e4"), viewModel.ready().plan.item.id)
        assertEquals(PlayerPrompt.StillWatching(episode("e5")), viewModel.ready().prompt)
        assertEquals(listOf(PlayerCommand.Pause), commands)

        viewModel.onAction(PlayerAction.PlayNext)
        testScheduler.advanceUntilIdle()
        assertEquals(ItemId("e5"), viewModel.ready().plan.item.id)
    }

    @Test
    fun interactingResetsTheStillWatchingCount() = runViewModelTest {
        preferences.setCreditsSkip(SkipMode.Auto)
        val chain = listOf("item", "e2", "e3", "e4", "e5").map(::episode)
        chain.zipWithNext().forEach { (current, next) -> sources.connector.nextEpisodes[current.id] = next }
        chain.forEach { sources.connector.items[it.id] = it }
        val viewModel = playerViewModel()

        repeat(4) {
            viewModel.onAction(PlayerAction.Interacted)
            viewModel.onAction(PlayerAction.Progressed(1_250.0, isPlaying = true))
            testScheduler.advanceUntilIdle()
        }

        assertEquals(ItemId("e5"), viewModel.ready().plan.item.id)
    }

    @Test
    fun withoutANextEpisodeOffersToSkipTheCredits() = runViewModelTest {
        sources.connector.item = episode("item")
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.Progressed(1_250.0, isPlaying = true))

        assertEquals(PlayerPrompt.Skip(MarkerKind.Credits, 1_240.0, 1_300.0), viewModel.ready().prompt)
    }

    @Test
    fun turningOffNextEpisodeKeepsTheCreditsSkip() = runViewModelTest {
        preferences.setPlaysNextEpisode(false)
        withNextEpisode()
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.Progressed(1_250.0, isPlaying = true))

        assertEquals(PlayerPrompt.Skip(MarkerKind.Credits, 1_240.0, 1_300.0), viewModel.ready().prompt)
    }

    @Test
    fun withoutACreditsMarkerUpNextShowsNearTheEnd() = runViewModelTest {
        withNextEpisode(episode("item", markers = emptyList()))
        val viewModel = playerViewModel()

        viewModel.onAction(PlayerAction.Progressed(1_270.0, isPlaying = true))
        assertNull(viewModel.ready().prompt)

        viewModel.onAction(PlayerAction.Progressed(1_281.0, isPlaying = true))
        assertIs<PlayerPrompt.UpNext>(viewModel.ready().prompt)
    }

    @Test
    fun seekingBackBeforeTheCreditsCancelsUpNext() = runViewModelTest {
        withNextEpisode()
        val viewModel = playerViewModel()
        viewModel.onAction(PlayerAction.Progressed(1_250.0, isPlaying = true))

        viewModel.onAction(PlayerAction.Progressed(600.0, isPlaying = true))
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.ready().prompt)
        assertEquals(ItemId("item"), viewModel.ready().plan.item.id)
    }

    @Test
    fun episodeButtonsPlayTheNeighbouringEpisodes() = runViewModelTest {
        withNextEpisode()
        sources.connector.items[ItemId("previous")] = episode("previous")
        sources.connector.previousEpisodes[ItemId("item")] = episode("previous")
        val viewModel = playerViewModel()

        assertEquals(ItemId("previous"), viewModel.ready().previousItem?.id)
        assertEquals(ItemId("next"), viewModel.ready().nextItem?.id)

        viewModel.onAction(PlayerAction.PlayPreviousItem)
        testScheduler.advanceUntilIdle()
        assertEquals(ItemId("previous"), viewModel.ready().plan.item.id)
    }

    @Test
    fun aMovieHasNoNeighbours() = runViewModelTest {
        val ready = playerViewModel().ready()

        assertNull(ready.previousItem)
        assertNull(ready.nextItem)
    }

    @Test
    fun controlSettingsAreSaved() = runViewModelTest {
        val viewModel = playerViewModel()
        val controls = PlayerControlSettings(showsSkipButtons = false, skipSeconds = 30, holdSpeed = HoldSpeed.Triple)

        viewModel.onAction(PlayerAction.UpdateControls(controls))

        assertEquals(controls, viewModel.ready().controls)
        assertEquals(controls, DefaultPlaybackPreferences(store, client).controls.value)
    }

    @Test
    fun findsTheChapterAtAPosition() = runViewModelTest {
        val chapters = listOf(Chapter("Opening", 0.0, null), Chapter("Heist", 300.0, null), Chapter("Escape", 900.0, null))
        sources.connector.item = testItem(details = MediaDetails(chapters = chapters))
        val ready = playerViewModel().ready()

        assertEquals(0, ready.chapterIndexAt(10.0))
        assertEquals(1, ready.chapterIndexAt(300.0))
        assertEquals(2, ready.chapterIndexAt(1_000.0))
    }

    private fun withNextEpisode(current: MediaItem = episode("item")) {
        sources.connector.item = current
        sources.connector.items[ItemId("next")] = episode("next")
        sources.connector.nextEpisodes[current.id] = episode("next")
    }

    private fun episode(id: String, markers: List<MediaMarker> = defaultMarkers) = testItem(
        id = id,
        type = MediaItemType.Episode,
        runtimeSeconds = 1_300.0,
        details = MediaDetails(seriesId = ItemId("series"), markers = markers),
    )

    private fun TestScope.playerViewModel(start: PlaybackStart = PlaybackStart()): PlayerViewModel {
        val repository = DefaultPlaybackRepository(sources.access, sources.serverNetwork)
        val reporter = PlaybackReporter(repository, backgroundScope)
        return PlayerViewModel(session.sourceId, ItemId("item"), start, appleCapabilities, false, repository, PlaybackPlanner(), reporter, preferences, pro)
            .also { testScheduler.advanceUntilIdle() }
    }

    private fun TestScope.recordCommands(viewModel: PlayerViewModel): List<PlayerCommand> = mutableListOf<PlayerCommand>().also { commands ->
        backgroundScope.launch { viewModel.commands.collect(commands::add) }
        testScheduler.runCurrent()
    }

    private fun PlayerViewModel.ready() = assertIs<PlayerState.Ready>(state.value)

    private companion object {
        val defaultMarkers = listOf(
            MediaMarker(MarkerKind.Intro, 60.0, 90.0),
            MediaMarker(MarkerKind.Credits, 1_240.0, endSeconds = null),
        )
    }
}
