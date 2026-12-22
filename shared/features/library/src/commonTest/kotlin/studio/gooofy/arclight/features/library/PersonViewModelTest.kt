package studio.gooofy.arclight.features.library

import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.CalendarDate
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.PersonProfile
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.presentation.PersonState
import studio.gooofy.arclight.features.library.presentation.PersonViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PersonViewModelTest {
    private val session = testSession()
    private val sources = TestSources(session)
    private val personId = ItemId("ben")

    @Test
    fun showsTheirMoviesAndShowsSeparately() = runViewModelTest {
        sources.connector.people[personId] = PersonProfile(
            id = personId,
            name = "Ben Affleck",
            overview = null,
            imageUrl = null,
            born = CalendarDate(1972, 8, 15),
            died = null,
            birthPlace = " Berkeley, California, USA",
        )
        sources.connector.personItems[personId] = listOf(
            testItem("accountant"),
            testItem("project-greenlight", type = MediaItemType.Series),
            testItem("argo"),
        )

        val viewModel = personViewModel()
        testScheduler.advanceUntilIdle()

        val ready = assertIs<PersonState.Ready>(viewModel.state.value)
        assertEquals(listOf("accountant", "argo"), ready.movies.map { it.id.value })
        assertEquals(listOf("project-greenlight"), ready.shows.map { it.id.value })
        assertEquals(listOf("Born 15 Aug 1972 in Berkeley, California, USA"), ready.facts)
        viewModel.clear()
    }

    @Test
    fun anUnreachableServerShowsItsError() = runViewModelTest {
        sources.connector.failingSources[session.sourceId] = AppError.Unreachable

        val viewModel = personViewModel().also { testScheduler.advanceUntilIdle() }

        assertEquals(PersonState.Failed(AppError.Unreachable), viewModel.state.value)
        viewModel.clear()
    }

    private fun TestScope.personViewModel() =
        PersonViewModel(session.sourceId, personId, DefaultLibraryRepository(sources.access, sources.sessionStore))
}
