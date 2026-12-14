package studio.gooofy.arclight.features.library

import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.LibraryType
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testLibrary
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.ServerSection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class HomeViewModelTest {
    private val living = testSession("living", "Living room")
    private val office = testSession("office", "Office")
    private val sources = TestSources(living, office).apply {
        connector.libraries[living.sourceId] = listOf(testLibrary(living.sourceId, "Movies"))
        connector.libraries[office.sourceId] = listOf(testLibrary(office.sourceId, "Shows"))
    }

    @Test
    fun showsOneSectionPerServer() = runViewModelTest {
        val viewModel = homeViewModel()

        assertEquals(
            listOf(
                ServerSection(living.sourceId, "Living room", sources.connector.libraries.getValue(living.sourceId)),
                ServerSection(office.sourceId, "Office", sources.connector.libraries.getValue(office.sourceId)),
            ),
            viewModel.state.value.servers,
        )
        assertFalse(viewModel.state.value.isLoading)
        viewModel.clear()
    }

    @Test
    fun unreachableServerOnlyFailsItsOwnSection() = runViewModelTest {
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable

        val viewModel = homeViewModel()

        val (livingSection, officeSection) = viewModel.state.value.servers
        assertEquals(1, livingSection.libraries.size)
        assertEquals(AppError.Unreachable, officeSection.error)
        viewModel.clear()
    }

    @Test
    fun refreshReloadsLibraries() = runViewModelTest {
        val viewModel = homeViewModel()
        sources.connector.failingSources[office.sourceId] = AppError.Server(500)

        viewModel.onAction(HomeAction.Refresh)
        testScheduler.advanceUntilIdle()

        assertEquals(AppError.Server(500), viewModel.state.value.servers.last().error)
        viewModel.clear()
    }

    @Test
    fun removingServerDropsItsSection() = runViewModelTest {
        val viewModel = homeViewModel()

        viewModel.onAction(HomeAction.RemoveServer(living.sourceId))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(office.sourceId), viewModel.state.value.servers.map { it.sourceId })
        viewModel.clear()
    }

    @Test
    fun removingLastServerShowsEmptyState() = runViewModelTest {
        val viewModel = homeViewModel()

        viewModel.onAction(HomeAction.RemoveServer(living.sourceId))
        viewModel.onAction(HomeAction.RemoveServer(office.sourceId))
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.state.value.hasServers)
        assertTrue(viewModel.state.value.servers.isEmpty())
        viewModel.clear()
    }

    @Test
    fun continueWatchingMergesServersByLastPlayed() = runViewModelTest {
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("old", lastPlayedAt = Instant.parse("2026-12-01T20:00:00Z")))
        sources.connector.continueWatching[office.sourceId] = listOf(testItem("new", lastPlayedAt = Instant.parse("2026-12-10T20:00:00Z")))

        val viewModel = homeViewModel()

        assertEquals(listOf("new", "old"), viewModel.state.value.continueWatching.map { it.id.value })
        viewModel.clear()
    }

    @Test
    fun nextUpLeavesOutEpisodesAlreadyInProgress() = runViewModelTest {
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("e1", type = MediaItemType.Episode))
        sources.connector.nextUp[living.sourceId] = listOf(testItem("e1", type = MediaItemType.Episode), testItem("e2", type = MediaItemType.Episode))

        val viewModel = homeViewModel()

        assertEquals(listOf("e2"), viewModel.state.value.nextUp.map { it.id.value })
        viewModel.clear()
    }

    @Test
    fun librariesWithTheSameNameMergeAcrossServers() = runViewModelTest {
        sources.connector.libraries[office.sourceId] = listOf(testLibrary(office.sourceId, "Movies"), testLibrary(office.sourceId, "Shows"))

        val viewModel = homeViewModel()

        val libraries = viewModel.state.value.libraries
        assertEquals(listOf("Movies", "Shows"), libraries.map { it.name })
        assertEquals(listOf(living.sourceId, office.sourceId), libraries.first().libraries.map { it.sourceId })
        viewModel.clear()
    }

    @Test
    fun mainMoviesAndShowsLibrariesComeFirst() = runViewModelTest {
        sources.connector.libraries[living.sourceId] = listOf(
            testLibrary(living.sourceId, "Movies"),
            testLibrary(living.sourceId, "Short Movies"),
            testLibrary(living.sourceId, "Music videos").copy(type = LibraryType.Mixed),
        )
        sources.connector.libraries[office.sourceId] = listOf(testLibrary(office.sourceId, "Shows").copy(type = LibraryType.Shows))

        val viewModel = homeViewModel()

        assertEquals(listOf("Movies", "Shows", "Short Movies", "Music videos"), viewModel.state.value.libraries.map { it.name })
        viewModel.clear()
    }

    @Test
    fun recentlyAddedHasARowPerLibraryNewestFirst() = runViewModelTest {
        sources.connector.libraries[office.sourceId] = listOf(testLibrary(office.sourceId, "Movies"), testLibrary(office.sourceId, "Shows"))
        sources.connector.libraryRecentlyAdded[ItemId("Movies")] = listOf(
            testItem("a", addedAt = Instant.parse("2026-12-02T00:00:00Z")),
            testItem("b", addedAt = Instant.parse("2026-12-05T00:00:00Z")),
        )

        val viewModel = homeViewModel()

        val rows = viewModel.state.value.recentlyAdded
        assertEquals(listOf("Movies"), rows.map { it.library.name })
        assertEquals(listOf("b", "b", "a", "a"), rows.single().items.map { it.id.value })
        viewModel.clear()
    }

    private fun TestScope.homeViewModel() =
        HomeViewModel(DefaultLibraryRepository(sources.access, sources.sessionStore)).also { testScheduler.advanceUntilIdle() }
}
