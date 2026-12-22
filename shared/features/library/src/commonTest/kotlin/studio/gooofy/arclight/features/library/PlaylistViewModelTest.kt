package studio.gooofy.arclight.features.library

import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.player.LibraryChanges
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.presentation.PlayLabel
import studio.gooofy.arclight.features.library.presentation.PlaylistState
import studio.gooofy.arclight.features.library.presentation.PlaylistViewModel
import studio.gooofy.arclight.features.library.presentation.playLabel
import studio.gooofy.arclight.features.library.presentation.playlistDetail
import studio.gooofy.arclight.features.library.presentation.summary
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaylistViewModelTest {
    private val session = testSession()
    private val sources = TestSources(session)
    private val playlistId = ItemId("watch-order")

    @Test
    fun keepsThePlaylistOrderAndSkipsWhatCantPlay() = runViewModelTest {
        sources.connector.playlists[playlistId] = listOf(
            testItem("b"),
            testItem("folder", type = MediaItemType.Folder),
            testItem("a"),
        )

        val state = ready()

        assertEquals(listOf("b", "a"), state.items.map { it.id.value })
        assertEquals(playlistId, state.start.playlistId)
    }

    @Test
    fun playStartsAtTheFirstUnwatchedItem() = runViewModelTest {
        sources.connector.playlists[playlistId] = listOf(
            testItem("first", played = true, runtimeSeconds = 3600.0),
            testItem("second", title = "Eye Spy", positionSeconds = 600.0, runtimeSeconds = 3600.0),
        )

        val state = ready()

        assertEquals(ItemId("second"), state.startItem?.id)
        assertEquals(PlayLabel("Resume", "2. Eye Spy, 50 min left"), state.playLabel)
        assertEquals("2 videos, 2 h", state.summary)
    }

    @Test
    fun aFullyWatchedPlaylistStartsOver() = runViewModelTest {
        sources.connector.playlists[playlistId] = listOf(testItem("first", played = true), testItem("second", played = true))

        val state = ready()

        assertEquals(ItemId("first"), state.startItem?.id)
        assertEquals(PlayLabel("Play", null), state.playLabel)
    }

    @Test
    fun playingAnItemMovesThePlaylistOn() = runViewModelTest {
        sources.connector.playlists[playlistId] = listOf(testItem("first"), testItem("second"))
        val changes = LibraryChanges()
        val viewModel = playlist(changes)

        sources.connector.playlists[playlistId] = listOf(testItem("first", played = true), testItem("second"))
        changes.changed(ItemId("first"))
        testScheduler.advanceUntilIdle()

        assertEquals(ItemId("second"), (viewModel.state.value as PlaylistState.Ready).startItem?.id)
        viewModel.clear()
    }

    @Test
    fun anUnreachableServerShowsItsError() = runViewModelTest {
        sources.connector.failingSources[session.sourceId] = AppError.Unreachable

        assertEquals(PlaylistState.Failed(AppError.Unreachable), playlist().state.value)
    }

    @Test
    fun episodesShowTheirShowAndNumber() {
        val episode = testItem(type = MediaItemType.Episode, runtimeSeconds = 2580.0)
            .copy(seriesName = "Agents of S.H.I.E.L.D.", seasonNumber = 1, episodeNumber = 4)

        assertEquals("Agents of S.H.I.E.L.D., S1 E4, 43 min", episode.playlistDetail)
    }

    private fun TestScope.ready() = playlist().state.value as PlaylistState.Ready

    private fun TestScope.playlist(changes: LibraryChanges = LibraryChanges()): PlaylistViewModel {
        sources.connector.items[playlistId] = testItem(playlistId.value, type = MediaItemType.Playlist, versions = emptyList())
        return PlaylistViewModel(session.sourceId, playlistId, DefaultLibraryRepository(sources.access, sources.sessionStore, changes))
            .also { testScheduler.advanceUntilIdle() }
    }
}
