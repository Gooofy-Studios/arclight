package studio.gooofy.arclight.features.library

import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.data.DefaultSearchHistory
import studio.gooofy.arclight.features.library.presentation.SearchAction
import studio.gooofy.arclight.features.library.presentation.SearchFilter
import studio.gooofy.arclight.features.library.presentation.SearchViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchViewModelTest {
    private val living = testSession("living", "Living room")
    private val office = testSession("office", "Office")
    private val preferences = InMemoryPreferenceStore()
    private val sources = TestSources(living, office).apply {
        connector.searchResults[living.sourceId] = listOf(testItem("movie"), testItem("show", type = MediaItemType.Series))
        connector.searchResults[office.sourceId] = listOf(testItem("episode", type = MediaItemType.Episode))
    }

    @Test
    fun typingSearchesEveryServerOnceItSettles() = runViewModelTest {
        val viewModel = searchViewModel()

        viewModel.onAction(SearchAction.ChangeQuery("th"))
        viewModel.onAction(SearchAction.ChangeQuery("the b"))
        testScheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("the b", "the b"), sources.connector.searchTerms)
        assertEquals(listOf("movie"), state.movies.map { it.id.value })
        assertEquals(listOf("show"), state.shows.map { it.id.value })
        assertEquals(listOf("episode"), state.episodes.map { it.id.value })
        viewModel.clear()
    }

    @Test
    fun showsFilterHidesMovies() = runViewModelTest {
        val viewModel = searchViewModel()

        viewModel.onAction(SearchAction.ChangeQuery("the"))
        viewModel.onAction(SearchAction.ChangeFilter(SearchFilter.Shows))
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.state.value.movies.isEmpty())
        assertEquals(2, viewModel.state.value.shows.size + viewModel.state.value.episodes.size)
        viewModel.clear()
    }

    @Test
    fun noMatchesNamesTheServers() = runViewModelTest {
        sources.connector.searchResults.clear()
        val viewModel = searchViewModel()

        viewModel.onAction(SearchAction.ChangeQuery("the godfather"))
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.state.value.showsNoMatches)
        assertEquals(
            "Nothing called \"the godfather\" on Living room or Office. Check the spelling.",
            viewModel.state.value.noMatchesMessage,
        )
        viewModel.clear()
    }

    @Test
    fun oneServerFailingStillShowsTheOthers() = runViewModelTest {
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable
        val viewModel = searchViewModel()

        viewModel.onAction(SearchAction.ChangeQuery("the"))
        testScheduler.advanceUntilIdle()

        assertEquals(null, viewModel.state.value.error)
        assertEquals(2, viewModel.state.value.results.size)
        viewModel.clear()
    }

    @Test
    fun submittedSearchesAreRememberedNewestFirst() = runViewModelTest {
        val viewModel = searchViewModel()

        listOf("dune", "the bear", "Dune").forEach {
            viewModel.onAction(SearchAction.ChangeQuery(it))
            viewModel.onAction(SearchAction.Submit)
        }
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("Dune", "the bear"), viewModel.state.value.recentTerms)
        assertEquals(listOf("Dune", "the bear"), DefaultSearchHistory(preferences).terms.value)
        viewModel.clear()
    }

    @Test
    fun recentTermsCanBeRemovedAndCleared() = runViewModelTest {
        DefaultSearchHistory(preferences).apply { add("dune"); add("the bear") }
        val viewModel = searchViewModel()

        viewModel.onAction(SearchAction.RemoveRecent("dune"))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("the bear"), viewModel.state.value.recentTerms)

        viewModel.onAction(SearchAction.ClearRecent)
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.state.value.recentTerms.isEmpty())
        viewModel.clear()
    }

    private fun TestScope.searchViewModel() =
        SearchViewModel(DefaultLibraryRepository(sources.access, sources.sessionStore), DefaultSearchHistory(preferences))
            .also { testScheduler.advanceUntilIdle() }
}
