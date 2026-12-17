package studio.gooofy.arclight.features.library

import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.presentation.FavoritesViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FavoritesViewModelTest {
    private val living = testSession("living", "Living room")
    private val sources = TestSources(living)

    @Test
    fun favoritesAreGroupedByType() = runViewModelTest {
        sources.connector.children = listOf(
            testItem("saga", type = MediaItemType.Collection),
            testItem("dune"),
            testItem("pilot", type = MediaItemType.Episode),
            testItem("severance", type = MediaItemType.Series),
        )

        val viewModel = favoritesViewModel()
        testScheduler.advanceUntilIdle()

        val sections = viewModel.state.value.sections
        assertEquals(listOf("Movies", "Shows", "Episodes", "Collections"), sections.map { it.title })
        assertEquals(listOf("dune"), sections.first().items.map { it.id.value })
        assertTrue(sources.connector.itemQueries.single().filters.isFavorite)
        viewModel.clear()
    }

    @Test
    fun noFavoritesShowsTheEmptyState() = runViewModelTest {
        val viewModel = favoritesViewModel()
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.state.value.isEmpty)
        viewModel.clear()
    }

    private fun TestScope.favoritesViewModel() = FavoritesViewModel(DefaultLibraryRepository(sources.access, sources.sessionStore))
}
