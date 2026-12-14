package studio.gooofy.arclight.features.library

import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.domain.BrowseSource
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.presentation.BrowseAction
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BrowseViewModelTest {
    private val session = testSession()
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

        val viewModel = BrowseViewModel(target, DefaultLibraryRepository(merged.access, merged.sessionStore))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("Alien", "Brazil", "Heat", "Jaws", "Ronin"), viewModel.state.value.items.map { it.title })
        assertEquals(5, viewModel.state.value.totalCount)
        assertEquals(setOf(MediaItemType.Movie), merged.connector.itemQueries.map { it.itemTypes }.distinct().single())
    }

    private fun movie(title: String) = testItem(title.lowercase()).copy(title = title, sortName = title)

    private fun browseViewModel() =
        BrowseViewModel(BrowseTarget(listOf(BrowseSource(session.sourceId, ItemId("folder")))), DefaultLibraryRepository(sources.access, sources.sessionStore))
}
