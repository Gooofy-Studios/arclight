package studio.gooofy.arclight.features.library

import studio.gooofy.arclight.core.player.OnlineRatings
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.appleCapabilities
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultHomeLayoutRepository
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.domain.BrowseSource
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.domain.LibrarySorts
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel
import studio.gooofy.arclight.features.library.presentation.DetailViewModel
import studio.gooofy.arclight.features.library.presentation.HomeSection
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.ItemMenu
import studio.gooofy.arclight.features.library.presentation.ItemMenuAction
import studio.gooofy.arclight.features.library.presentation.ItemMenuEntry
import studio.gooofy.arclight.features.library.presentation.ItemMenuViewModel
import studio.gooofy.arclight.features.library.DetailViewModelTest.FirstVersionChoices
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UnifiedLibraryScreensTest {
    private val home = testSession("home", "Home")
    private val office = testSession("office", "Office")
    private val sources = TestSources(home, office)
    private val repository = DefaultLibraryRepository(sources.access, sources.sessionStore)
    private val unified = Unified(repository)

    @Test
    fun markingWatchedMarksEveryCopy() = runViewModelTest {
        sources.connector.catalog[office.sourceId] = listOf(movie("b", office.sourceId))
        val viewModel = ItemMenuViewModel(repository, DefaultHomeLayoutRepository(InMemoryPreferenceStore()), unified.finder)

        viewModel.onAction(ItemMenuAction.Select(ItemMenu(movie("a", home.sourceId)), ItemMenuEntry.MarkWatched))
        testScheduler.runCurrent()
        viewModel.onAction(ItemMenuAction.Undo)
        testScheduler.runCurrent()

        assertEquals(
            listOf(ItemId("a") to true, ItemId("b") to true, ItemId("a") to false, ItemId("b") to false),
            sources.connector.playedChanges,
        )
        viewModel.clear()
    }

    @Test
    fun favoritingFavoritesEveryCopy() = runViewModelTest {
        sources.connector.catalog[office.sourceId] = listOf(movie("b", office.sourceId))
        val viewModel = ItemMenuViewModel(repository, DefaultHomeLayoutRepository(InMemoryPreferenceStore()), unified.finder)

        viewModel.onAction(ItemMenuAction.Select(ItemMenu(movie("a", home.sourceId)), ItemMenuEntry.RemoveFromFavorites))
        testScheduler.runCurrent()

        assertEquals(listOf(ItemId("b") to false, ItemId("a") to false), sources.connector.favoriteChanges)
        viewModel.clear()
    }

    @Test
    fun continueWatchingShowsOneItemPerTitle() = runViewModelTest {
        sources.connector.continueWatching[home.sourceId] = listOf(movie("a", home.sourceId).copy(userData = testItem(positionSeconds = 60.0).userData))
        sources.connector.continueWatching[office.sourceId] = listOf(movie("b", office.sourceId).copy(userData = testItem(positionSeconds = 600.0).userData))

        val viewModel = HomeViewModel(repository, DefaultHomeLayoutRepository(InMemoryPreferenceStore()), ProAccess.Unlocked, unified.titles, unified.settings)
        testScheduler.advanceUntilIdle()

        val row = viewModel.state.value.sections.filterIsInstance<HomeSection.ContinueWatching>().single().items
        assertEquals(listOf("a"), row.ids)
        assertEquals(600.0, row.single().userData.positionSeconds)
        viewModel.clear()
    }

    @Test
    fun turningMergingOffReloadsHomeWithEveryCopy() = runViewModelTest {
        sources.connector.continueWatching[home.sourceId] = listOf(movie("a", home.sourceId))
        sources.connector.continueWatching[office.sourceId] = listOf(movie("b", office.sourceId))
        val viewModel = HomeViewModel(repository, DefaultHomeLayoutRepository(InMemoryPreferenceStore()), ProAccess.Unlocked, unified.titles, unified.settings)
        testScheduler.advanceUntilIdle()

        unified.settings.setMergesTitles(false)
        testScheduler.advanceUntilIdle()

        val row = viewModel.state.value.sections.filterIsInstance<HomeSection.ContinueWatching>().single().items
        assertEquals(setOf("a", "b"), row.ids.toSet())
        viewModel.clear()
    }

    @Test
    fun browseCountsMergedTitlesOnce() = runViewModelTest {
        sources.connector.childrenByParent[ItemId("home-movies")] = listOf(movie("a", home.sourceId), testItem("c", sourceId = home.sourceId, title = "Heat"))
        sources.connector.childrenByParent[ItemId("office-movies")] = listOf(movie("b", office.sourceId))
        val target = BrowseTarget(
            listOf(BrowseSource(home.sourceId, ItemId("home-movies")), BrowseSource(office.sourceId, ItemId("office-movies"))),
            setOf(MediaItemType.Movie),
        )

        val viewModel = BrowseViewModel(target, repository, LibrarySorts(InMemoryPreferenceStore()), unified.titles)
        testScheduler.advanceUntilIdle()

        assertEquals(setOf("a", "c"), viewModel.state.value.items.ids.toSet())
        assertEquals("2 movies", viewModel.state.value.countLabel)
        assertTrue(!viewModel.state.value.canLoadMore)
        viewModel.clear()
    }

    @Test
    fun detailShowsWatchStateFromEveryCopy() = runViewModelTest {
        sources.connector.items[ItemId("a")] = movie("a", home.sourceId)
        sources.connector.catalog[office.sourceId] = listOf(movie("b", office.sourceId).copy(userData = testItem(played = true).userData))

        val viewModel = DetailViewModel(home.sourceId, ItemId("a"), appleCapabilities, repository, FirstVersionChoices, unified.finder, OnlineRatings.None)
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.state.value.item!!.userData.played)
        viewModel.clear()
    }

    @Test
    fun showDetailCombinesEpisodeStateAndPlaysTheFurthestNextEpisode() = runViewModelTest {
        val season = testItem("season-a", sourceId = home.sourceId, type = MediaItemType.Season).copy(episodeNumber = 1)
        sources.connector.items[ItemId("show-a")] = show("show-a", home.sourceId)
        sources.connector.childrenByParent[ItemId("show-a")] = listOf(season)
        sources.connector.seasonEpisodes[ItemId("season-a")] = listOf(episode("a1", home.sourceId, "show-a", 1), episode("a2", home.sourceId, "show-a", 2))
        sources.connector.catalog[office.sourceId] = listOf(show("show-b", office.sourceId))
        sources.connector.seriesEpisodes[ItemId("show-b")] = listOf(
            episode("b1", office.sourceId, "show-b", 1).copy(userData = testItem(played = true).userData),
            episode("b2", office.sourceId, "show-b", 2),
        )
        sources.connector.seriesNextUp[ItemId("show-a")] = listOf(episode("a1", home.sourceId, "show-a", 1))
        sources.connector.seriesNextUp[ItemId("show-b")] = listOf(episode("b2", office.sourceId, "show-b", 2))

        val viewModel = DetailViewModel(home.sourceId, ItemId("show-a"), appleCapabilities, repository, FirstVersionChoices, unified.finder, OnlineRatings.None)
        testScheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf(true, false), state.episodes.map { it.userData.played })
        assertEquals("a2", state.playTarget?.id?.value)
        viewModel.clear()
    }
}
