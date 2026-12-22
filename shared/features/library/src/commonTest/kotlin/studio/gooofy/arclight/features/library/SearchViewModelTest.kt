package studio.gooofy.arclight.features.library

import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.data.DefaultSearchHistory
import studio.gooofy.arclight.features.library.domain.TextMatch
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
    private val batman = testItem(sourceId = living.sourceId, id = "movie", title = "The Batman", details = MediaDetails(communityRating = 7.8, genres = listOf("Action", "Crime")))
    private val bear = testItem(sourceId = living.sourceId, id = "show", type = MediaItemType.Series, title = "The Bear", details = MediaDetails(genres = listOf("Comedy", "Drama")))
    private val shield = testItem(sourceId = living.sourceId, id = "shield", type = MediaItemType.Series, title = "Marvel's Agents of S.H.I.E.L.D.", details = MediaDetails(genres = listOf("Action")))
    private val episode = testItem(sourceId = living.sourceId, id = "episode", type = MediaItemType.Episode, title = "The Bear Returns")
    private val sources = TestSources(living, office).apply {
        connector.searchResults[living.sourceId] = listOf(batman, bear)
        connector.searchResults[office.sourceId] = listOf(episode)
    }

    @Test
    fun typingSearchesEveryServerOnceItSettles() = runViewModelTest {
        val viewModel = searchViewModel()

        viewModel.onAction(SearchAction.ChangeQuery("th"))
        viewModel.onAction(SearchAction.ChangeQuery("the b"))
        testScheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("the b", "the b"), sources.connector.searchTerms)
        assertEquals("show", state.shownBestMatch?.hit?.item?.id?.value)
        assertEquals(listOf("movie"), state.movies.map { it.item.id.value })
        assertEquals(listOf("episode"), state.episodes.map { it.item.id.value })
        viewModel.clear()
    }

    @Test
    fun showsFilterHidesMovies() = runViewModelTest {
        val viewModel = searchViewModel()

        viewModel.onAction(SearchAction.ChangeQuery("the"))
        viewModel.onAction(SearchAction.ChangeFilter(SearchFilter.Shows))
        testScheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals("show", state.shownBestMatch?.hit?.item?.id?.value)
        assertTrue(state.movies.isEmpty())
        assertEquals(1, state.episodes.size)
        viewModel.clear()
    }

    @Test
    fun titleIndexMatchesPunctuationAndTypos() = runViewModelTest {
        sources.connector.titles[living.sourceId] = listOf(shield, bear)
        val viewModel = searchViewModel()

        listOf("shield", "sheild").forEach { term ->
            viewModel.onAction(SearchAction.ChangeQuery(term))
            testScheduler.advanceUntilIdle()
            val best = viewModel.state.value.shownBestMatch?.hit
            assertEquals("shield", best?.item?.id?.value, term)
            assertEquals(TextMatch(19, 11), best?.match, term)
        }
        viewModel.clear()
    }

    @Test
    fun matchedWordsAreHighlighted() = runViewModelTest {
        val viewModel = searchViewModel()

        viewModel.onAction(SearchAction.ChangeQuery("bear"))
        testScheduler.advanceUntilIdle()

        assertEquals(TextMatch(4, 4), viewModel.state.value.shownBestMatch?.hit?.match)
        viewModel.clear()
    }

    @Test
    fun bestShowPlaysItsNextEpisode() = runViewModelTest {
        sources.connector.items[bear.id] = bear
        sources.connector.seriesNextUp[bear.id] = listOf(episode)
        val viewModel = searchViewModel()

        viewModel.onAction(SearchAction.ChangeQuery("bear"))
        testScheduler.advanceUntilIdle()

        assertEquals(episode, viewModel.state.value.shownBestMatch?.playTarget)
        viewModel.clear()
    }

    @Test
    fun peopleFilterShowsOnlyPeople() = runViewModelTest {
        sources.connector.searchPeople[living.sourceId] = listOf(Person(ItemId("denis"), "Denis Villeneuve", role = null, imageUrl = null))
        val viewModel = searchViewModel()

        viewModel.onAction(SearchAction.ChangeQuery("villeneuve"))
        viewModel.onAction(SearchAction.ChangeFilter(SearchFilter.People))
        testScheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("Denis Villeneuve"), state.shownPeople.map { it.person.name })
        assertEquals(TextMatch(6, 10), state.shownPeople.single().match)
        assertEquals(null, state.shownBestMatch)
        viewModel.clear()
    }

    @Test
    fun browseGenresComeFromTheMostCommonGenres() = runViewModelTest {
        sources.connector.titles[living.sourceId] = listOf(batman, bear, shield)
        val viewModel = searchViewModel()

        assertEquals("Action", viewModel.state.value.genres.first().name)
        assertEquals(setOf("Action"), viewModel.state.value.genres.first().target.fixedGenres)
        viewModel.clear()
    }

    @Test
    fun horrorAndThrillerShareOneTile() = runViewModelTest {
        sources.connector.titles[living.sourceId] = listOf(
            testItem(sourceId = living.sourceId, id = "it", details = MediaDetails(genres = listOf("Horror", "Thriller"))),
            testItem(sourceId = living.sourceId, id = "seven", details = MediaDetails(genres = listOf("Thriller"))),
        )
        val viewModel = searchViewModel()

        val tile = viewModel.state.value.genres.single()
        assertEquals("Horror", tile.name)
        assertEquals(setOf("Horror", "Thriller"), tile.target.fixedGenres)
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
            "Nothing called \"the godfather\" on Living room or Office. Check the spelling, or try an actor or director.",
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
        assertEquals(2, viewModel.state.value.titles.size)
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

    @Test
    fun removingAServerDropsItsTitles() = runViewModelTest {
        sources.connector.titles[living.sourceId] = listOf(batman, bear)
        val viewModel = searchViewModel()
        viewModel.onAction(SearchAction.ChangeQuery("the"))
        testScheduler.advanceUntilIdle()

        sources.sessionStore.remove(living.sourceId)
        testScheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals("the", state.query)
        assertTrue(state.titles.isEmpty())
        assertEquals(null, state.bestMatch)
        assertTrue(state.genres.isEmpty())
        assertEquals(listOf("episode"), state.episodeHits.map { it.item.id.value })
        viewModel.clear()
    }

    private fun TestScope.searchViewModel() =
        DefaultLibraryRepository(sources.access, sources.sessionStore).let { SearchViewModel(it, DefaultSearchHistory(preferences), Unified(it).titles) }
            .also { testScheduler.advanceUntilIdle() }
}
