package studio.gooofy.arclight.features.library

import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.domain.BrowseSource
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.domain.LibrarySorts
import studio.gooofy.arclight.features.library.presentation.BrowseAction
import studio.gooofy.arclight.features.library.presentation.BrowseMode
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel
import studio.gooofy.arclight.features.library.presentation.FilterKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BrowseViewModelTest {
    private val session = testSession()
    private val sorts = LibrarySorts(InMemoryPreferenceStore())
    private val sources = TestSources(session).apply {
        connector.children = List(150) { testItem("item$it") }
    }

    @Test
    fun loadsFirstPageOnOpen() = runViewModelTest {
        val viewModel = browseViewModel()
        assertTrue(viewModel.state.value.isLoading)

        testScheduler.advanceUntilIdle()

        assertEquals(100, viewModel.state.value.items.size)
        assertEquals(150, viewModel.state.value.totalCount)
        assertTrue(viewModel.state.value.canLoadMore)
    }

    @Test
    fun loadMoreAppendsTheNextPage() = runViewModelTest {
        val viewModel = browseViewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onAction(BrowseAction.LoadMore)
        testScheduler.advanceUntilIdle()

        assertEquals(sources.connector.children, viewModel.state.value.items)
        assertEquals(listOf(0, 100), sources.connector.itemQueries.map { it.startIndex })
        assertFalse(viewModel.state.value.canLoadMore)
    }

    @Test
    fun ignoresLoadMoreWhileLoading() = runViewModelTest {
        val viewModel = browseViewModel()

        viewModel.onAction(BrowseAction.LoadMore)
        testScheduler.advanceUntilIdle()

        assertEquals(1, sources.connector.itemQueries.size)
    }

    @Test
    fun retryRecoversFromAnError() = runViewModelTest {
        sources.connector.failure = AppError.Unreachable
        val viewModel = browseViewModel()
        testScheduler.advanceUntilIdle()

        assertEquals(AppError.Unreachable, viewModel.state.value.error)
        assertFalse(viewModel.state.value.canLoadMore)

        sources.connector.failure = null
        viewModel.onAction(BrowseAction.Retry)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.state.value.error)
        assertEquals(100, viewModel.state.value.items.size)
    }

    @Test
    fun mergesLibrariesFromSeveralServersByName() = runViewModelTest {
        val office = testSession("office", "Office")
        val merged = TestSources(session, office).apply {
            connector.childrenByParent[ItemId("living-movies")] = listOf(movie("Alien"), movie("Heat"), movie("Ronin"))
            connector.childrenByParent[ItemId("office-movies")] = listOf(movie("Brazil"), movie("Jaws"))
        }
        val target = BrowseTarget(
            listOf(BrowseSource(session.sourceId, ItemId("living-movies")), BrowseSource(office.sourceId, ItemId("office-movies"))),
            setOf(MediaItemType.Movie),
        )

        val viewModel = BrowseViewModel(target, DefaultLibraryRepository(merged.access, merged.sessionStore), sorts)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("Alien", "Brazil", "Heat", "Jaws", "Ronin"), viewModel.state.value.items.map { it.title })
        assertEquals(5, viewModel.state.value.totalCount)
        assertEquals(setOf(setOf(MediaItemType.Movie), setOf(MediaItemType.Collection)), merged.connector.itemQueries.map { it.itemTypes }.toSet())
    }

    @Test
    fun foldersHaveNoFilters() = runViewModelTest {
        val viewModel = browseViewModel()
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.state.value.isFilterable)
        assertNull(sources.connector.itemQueries.single().sort)
    }

    @Test
    fun filteringRestartsFromTheFirstPage() = runViewModelTest {
        sources.connector.genres[ItemId("movies")] = listOf("Drama", "Action")
        val viewModel = browseViewModel(movies)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(BrowseAction.LoadMore)
        testScheduler.advanceUntilIdle()

        val genre = viewModel.state.value.filterChips.first { it.kind == FilterKind.Genre }
        assertEquals(listOf("Action", "Drama"), genre.options)
        viewModel.onAction(BrowseAction.SelectFilter(FilterKind.Genre, 1))
        viewModel.onAction(BrowseAction.SelectFilter(FilterKind.Decade, 0))
        testScheduler.advanceUntilIdle()

        val query = sources.connector.itemQueries.last()
        assertEquals(ItemFilters(genre = "Drama", decade = 2020), query.filters)
        assertEquals(0, query.startIndex)
        assertEquals(100, viewModel.state.value.items.size)
        assertEquals("Drama", viewModel.state.value.filterChips.first { it.kind == FilterKind.Genre }.label)

        viewModel.onAction(BrowseAction.ClearFilters)
        testScheduler.advanceUntilIdle()
        assertTrue(sources.connector.itemQueries.last().filters.isEmpty)
    }

    @Test
    fun showLibrariesOnlyOfferTitleFilters() = runViewModelTest {
        val shows = BrowseTarget(listOf(BrowseSource(session.sourceId, ItemId("shows"))), setOf(MediaItemType.Series))
        val viewModel = browseViewModel(shows)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(FilterKind.Decade, FilterKind.Watched), viewModel.state.value.filterChips.map { it.kind })
    }

    @Test
    fun sortIsRememberedPerLibrary() = runViewModelTest {
        browseViewModel(movies).onAction(BrowseAction.SelectSort(ItemSort(SortField.DateAdded)))
        testScheduler.advanceUntilIdle()

        val reopened = browseViewModel(movies)
        testScheduler.advanceUntilIdle()
        assertEquals(ItemSort(SortField.DateAdded, descending = true), reopened.state.value.sort)
        assertEquals(ItemSort(SortField.DateAdded, descending = true), sources.connector.itemQueries.last().sort)

        assertEquals(listOf(true, false), reopened.state.value.sortDirections.map { it.descending })

        reopened.onAction(BrowseAction.SelectSort(ItemSort(SortField.DateAdded, descending = false)))
        testScheduler.advanceUntilIdle()
        assertEquals(ItemSort(SortField.DateAdded, descending = false), sources.connector.itemQueries.last().sort)
        assertEquals(ItemSort(), browseViewModel(BrowseTarget(listOf(BrowseSource(session.sourceId, ItemId("other"))), setOf(MediaItemType.Movie))).state.value.sort)
    }

    @Test
    fun movieLibrariesWithCollectionsOfferACollectionsMode() = runViewModelTest {
        sources.connector.children = listOf(testItem("saga", type = MediaItemType.Collection))
        val viewModel = browseViewModel(movies)
        testScheduler.advanceUntilIdle()
        assertEquals(BrowseMode.entries, viewModel.state.value.modes)

        viewModel.onAction(BrowseAction.SelectMode(BrowseMode.Collections))
        testScheduler.advanceUntilIdle()

        val query = sources.connector.itemQueries.last()
        assertEquals(setOf(MediaItemType.Collection), query.itemTypes)
        assertTrue(query.filters.isEmpty)
        assertFalse(viewModel.state.value.isFilterable)
    }

    @Test
    fun collectionsOpenInReleaseOrder() = runViewModelTest {
        val viewModel = browseViewModel(BrowseTarget.folder(testItem("saga", type = MediaItemType.Collection)))
        testScheduler.advanceUntilIdle()

        assertEquals(ItemSort(SortField.ReleaseDate, descending = false), sources.connector.itemQueries.single().sort)
        assertTrue(viewModel.state.value.modes.isEmpty())
    }

    private fun movie(title: String) = testItem(title.lowercase()).copy(title = title, sortName = title)

    private val movies = BrowseTarget(listOf(BrowseSource(session.sourceId, ItemId("movies"))), setOf(MediaItemType.Movie))

    private fun browseViewModel(target: BrowseTarget = BrowseTarget(listOf(BrowseSource(session.sourceId, ItemId("folder"))))) =
        BrowseViewModel(target, DefaultLibraryRepository(sources.access, sources.sessionStore), sorts)
}
