package studio.gooofy.arclight.features.library

import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Resolution
import studio.gooofy.arclight.core.model.WatchState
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
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel
import studio.gooofy.arclight.features.library.presentation.FilterGroupKind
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
    fun showsTheLoadingFooterUntilTheLastPage() = runViewModelTest {
        val viewModel = browseViewModel()
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.state.value.showsMoreFooter)

        viewModel.onAction(BrowseAction.LoadMore)
        assertTrue(viewModel.state.value.showsMoreFooter)
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.state.value.showsMoreFooter)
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

        val viewModel = DefaultLibraryRepository(merged.access, merged.sessionStore).let { BrowseViewModel(target, it, sorts, Unified(it).titles) }
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("Alien", "Brazil", "Heat", "Jaws", "Ronin"), viewModel.state.value.items.map { it.title })
        assertEquals(5, viewModel.state.value.totalCount)
        assertEquals(setOf(setOf(MediaItemType.Movie)), merged.connector.itemQueries.map { it.itemTypes }.toSet())
    }

    @Test
    fun foldersHaveNoFilters() = runViewModelTest {
        val viewModel = browseViewModel()
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.state.value.isFilterable)
        assertNull(sources.connector.itemQueries.single().sort)
    }

    @Test
    fun fixedGenresAlwaysApplyAndCannotBeChanged() = runViewModelTest {
        sources.connector.genres[ItemId("movies")] = listOf("Drama", "Action")
        val viewModel = browseViewModel(movies.copy(fixedGenres = setOf("Horror", "Thriller")))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(BrowseAction.OpenFilters)

        assertEquals(setOf("Horror", "Thriller"), sources.connector.itemQueries.single().filters.genres)
        assertTrue(viewModel.state.value.sheet!!.groups.none { it.kind == FilterGroupKind.Genre })
        assertTrue(viewModel.state.value.filters.isEmpty)
    }

    @Test
    fun filtersApplyFromTheSheetAndRestartFromTheFirstPage() = runViewModelTest {
        sources.connector.genres[ItemId("movies")] = listOf("Drama", "Action")
        val viewModel = browseViewModel(movies)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(BrowseAction.LoadMore)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(BrowseAction.OpenFilters)
        val genre = viewModel.state.value.sheet!!.groups.first { it.kind == FilterGroupKind.Genre }
        assertEquals(listOf("Action", "Drama"), genre.options.map { it.label })
        viewModel.onAction(BrowseAction.ToggleFilter(FilterGroupKind.Genre, 0))
        viewModel.onAction(BrowseAction.ToggleFilter(FilterGroupKind.Genre, 1))
        viewModel.onAction(BrowseAction.ToggleFilter(FilterGroupKind.Picture, 0))
        testScheduler.advanceUntilIdle()

        val draft = ItemFilters(resolutions = setOf(Resolution.UHD), genres = setOf("Action", "Drama"))
        assertEquals(draft, viewModel.state.value.sheet!!.filters)
        assertEquals(150, viewModel.state.value.sheet!!.matchCount)
        assertEquals(0, sources.connector.itemQueries.last().limit)
        assertTrue(viewModel.state.value.filters.isEmpty)

        viewModel.onAction(BrowseAction.ApplyFilters)
        testScheduler.advanceUntilIdle()

        val query = sources.connector.itemQueries.last()
        assertEquals(draft, query.filters)
        assertEquals(0, query.startIndex)
        assertEquals(100, viewModel.state.value.items.size)
        assertNull(viewModel.state.value.sheet)
    }

    @Test
    fun watchStatesAreExclusiveButFavoritesCombine() = runViewModelTest {
        val viewModel = browseViewModel(movies)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(BrowseAction.OpenFilters)

        viewModel.onAction(BrowseAction.ToggleFilter(FilterGroupKind.Activity, WatchState.Unwatched.ordinal))
        viewModel.onAction(BrowseAction.ToggleFilter(FilterGroupKind.Activity, WatchState.InProgress.ordinal))
        viewModel.onAction(BrowseAction.ToggleFilter(FilterGroupKind.Activity, WatchState.entries.size))

        assertEquals(ItemFilters(watchState = WatchState.InProgress, isFavorite = true), viewModel.state.value.sheet!!.filters)
        viewModel.onAction(BrowseAction.ResetFilters)
        assertTrue(viewModel.state.value.sheet!!.filters.isEmpty)
    }

    @Test
    fun closingTheSheetKeepsTheCurrentFilters() = runViewModelTest {
        val viewModel = browseViewModel(movies)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(BrowseAction.OpenFilters)
        viewModel.onAction(BrowseAction.ToggleFilter(FilterGroupKind.Sound, 0))

        viewModel.onAction(BrowseAction.CloseFilters)
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.state.value.filters.isEmpty)
        assertEquals(1, sources.connector.itemQueries.count { it.limit > 0 })
    }

    @Test
    fun showLibrariesOnlyOfferTitleFilters() = runViewModelTest {
        val shows = BrowseTarget(listOf(BrowseSource(session.sourceId, ItemId("shows"))), setOf(MediaItemType.Series))
        val viewModel = browseViewModel(shows)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(BrowseAction.OpenFilters)

        assertEquals(listOf(FilterGroupKind.Activity), viewModel.state.value.sheet!!.groups.map { it.kind })
    }

    @Test
    fun sortIsRememberedPerLibrary() = runViewModelTest {
        browseViewModel(movies).onAction(BrowseAction.Sort(SortField.DateAdded))
        testScheduler.advanceUntilIdle()

        val reopened = browseViewModel(movies)
        testScheduler.advanceUntilIdle()
        assertEquals(ItemSort(SortField.DateAdded, descending = true), reopened.state.value.sort)
        assertEquals(ItemSort(SortField.DateAdded, descending = true), sources.connector.itemQueries.last().sort)

        reopened.onAction(BrowseAction.OpenSort)
        reopened.onAction(BrowseAction.Sort(SortField.DateAdded))
        testScheduler.advanceUntilIdle()
        assertFalse(reopened.state.value.isSortOpen)
        assertFalse(reopened.state.value.sortOptions.single { it.isSelected }.sort.descending)
        assertEquals(ItemSort(SortField.DateAdded, descending = false), sources.connector.itemQueries.last().sort)
        assertEquals(ItemSort(), browseViewModel(BrowseTarget(listOf(BrowseSource(session.sourceId, ItemId("other"))), setOf(MediaItemType.Movie))).state.value.sort)
    }

    @Test
    fun collectionsOpenInReleaseOrder() = runViewModelTest {
        val viewModel = browseViewModel(BrowseTarget.folder(testItem("saga", type = MediaItemType.Collection)))
        testScheduler.advanceUntilIdle()

        assertEquals(ItemSort(SortField.ReleaseDate, descending = false), sources.connector.itemQueries.single().sort)
        assertFalse(viewModel.state.value.isFilterable)
    }

    @Test
    fun changedItemsAreRefreshedInPlace() = runViewModelTest {
        val repository = DefaultLibraryRepository(sources.access, sources.sessionStore)
        val viewModel = BrowseViewModel(BrowseTarget(listOf(BrowseSource(session.sourceId, ItemId("folder")))), repository, sorts, Unified(repository).titles)
        testScheduler.advanceUntilIdle()
        val first = viewModel.state.value.items.first()
        sources.connector.item = first.copy(title = "Fresh")

        repository.setPlayed(first.sourceId, first.id, played = true)
        testScheduler.advanceUntilIdle()

        assertEquals("Fresh", viewModel.state.value.items.first().title)
    }

    @Test
    fun startsWithTheTargetsFilters() = runViewModelTest {
        val filters = ItemFilters(resolutions = setOf(Resolution.UHD))
        val viewModel = browseViewModel(movies.copy(filters = filters))
        testScheduler.advanceUntilIdle()

        assertEquals(filters, viewModel.state.value.filters)
        assertEquals(filters, sources.connector.itemQueries.single().filters)
    }

    @Test
    fun newCollectionIsCreatedOnTheFirstServerAndTheListReloads() = runViewModelTest {
        val viewModel = browseViewModel(movies.collections)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(BrowseAction.CreateCollection("  Heist night "))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf<Pair<String, ItemId?>>("Heist night" to null), sources.connector.createdCollections)
        assertEquals(2, sources.connector.itemQueries.size)
    }

    private fun movie(title: String) = testItem(title.lowercase()).copy(title = title, sortName = title)

    private val movies = BrowseTarget(listOf(BrowseSource(session.sourceId, ItemId("movies"))), setOf(MediaItemType.Movie))

    private fun browseViewModel(target: BrowseTarget = BrowseTarget(listOf(BrowseSource(session.sourceId, ItemId("folder"))))) =
        DefaultLibraryRepository(sources.access, sources.sessionStore).let { BrowseViewModel(target, it, sorts, Unified(it).titles) }
}
