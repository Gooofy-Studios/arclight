package studio.gooofy.arclight.features.library

import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.presentation.CollectionState
import studio.gooofy.arclight.features.library.presentation.CollectionViewModel
import kotlin.test.Test
import kotlin.test.assertEquals

class CollectionViewModelTest {
    private val session = testSession()
    private val sources = TestSources(session).apply {
        connector.item = testItem("saga", type = MediaItemType.Collection, title = "Denis Villeneuve")
        connector.childrenByParent[ItemId("saga")] = listOf(
            testItem("arrival", title = "Arrival", played = true, runtimeSeconds = 6960.0),
            testItem("br2049", title = "Blade Runner 2049", runtimeSeconds = 9840.0),
            testItem("dune2", title = "Dune: Part Two", runtimeSeconds = 9960.0),
        )
    }

    @Test
    fun showsFactsAndTheNextMovieInReleaseOrder() = runViewModelTest {
        val viewModel = collection()

        val state = viewModel.state.value as CollectionState.Ready
        assertEquals("Denis Villeneuve", state.collection.title)
        assertEquals(listOf("3 movies", "1 watched", "7 h 26 min"), state.facts)
        assertEquals("Play next: Blade Runner 2049", state.playLabel)
        assertEquals(ItemSort(SortField.ReleaseDate, descending = false), sources.connector.itemQueries.single().sort)
        viewModel.clear()
    }

    @Test
    fun unwatchedCollectionsStartFromTheFirstMovie() = runViewModelTest {
        sources.connector.childrenByParent[ItemId("saga")] = listOf(testItem("arrival", title = "Arrival"), testItem("dune2", title = "Dune"))

        val state = collection().state.value as CollectionState.Ready

        assertEquals("Play Arrival", state.playLabel)
        assertEquals(listOf("2 movies"), state.facts)
    }

    @Test
    fun anUnreachableServerShowsItsError() = runViewModelTest {
        sources.connector.failingSources[session.sourceId] = AppError.Unreachable

        val viewModel = collection()

        assertEquals(CollectionState.Failed(AppError.Unreachable), viewModel.state.value)
        viewModel.clear()
    }

    private fun TestScope.collection() =
        CollectionViewModel(session.sourceId, ItemId("saga"), DefaultLibraryRepository(sources.access, sources.sessionStore)).also { testScheduler.advanceUntilIdle() }
}
