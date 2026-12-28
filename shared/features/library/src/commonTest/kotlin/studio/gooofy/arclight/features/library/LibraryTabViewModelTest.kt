package studio.gooofy.arclight.features.library

import kotlinx.coroutines.Job
import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.LibraryType
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testLibrary
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.features.library.data.DefaultHomeLayoutRepository
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.data.DefaultUnifiedLibraryRepository
import studio.gooofy.arclight.features.library.domain.RowPoster
import studio.gooofy.arclight.features.library.presentation.LibraryTabAction
import studio.gooofy.arclight.features.library.presentation.LibraryTabViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LibraryTabViewModelTest {
    private val living = testSession("living", "Living room")
    private val office = testSession("office", "Office")
    private val store = InMemoryPreferenceStore()
    private val layout = DefaultHomeLayoutRepository(store)
    private val unified = DefaultUnifiedLibraryRepository(store)
    private val sources = TestSources(living, office).apply {
        connector.libraries[living.sourceId] = listOf(
            testLibrary(living.sourceId, "Movies"),
            testLibrary(living.sourceId, "Shorts"),
            testLibrary(living.sourceId, "Kids").copy(type = LibraryType.Mixed),
            testLibrary(living.sourceId, "Collections").copy(type = LibraryType.Collections),
            testLibrary(living.sourceId, "Playlists").copy(type = LibraryType.Playlists),
        )
        connector.libraries[office.sourceId] = listOf(
            testLibrary(office.sourceId, "Films"),
            testLibrary(office.sourceId, "TV").copy(type = LibraryType.Shows),
        )
    }

    @Test
    fun segmentsFollowTheDesignThenOtherLibraries() = runViewModelTest {
        val viewModel = libraryTab()

        val segments = viewModel.state.value.segments
        assertEquals(listOf("Movies", "Shows", "Collections", "Shorts", "Kids", "Playlists"), segments.map { it.title })
        assertEquals(listOf(living.sourceId, office.sourceId), segments.first().target.sources.map { it.sourceId })
        assertEquals(setOf(MediaItemType.Collection), segments[2].target.itemTypes)
        viewModel.clear()
    }

    @Test
    fun otherLibrariesSitBehindMore() = runViewModelTest {
        val viewModel = libraryTab()
        val state = viewModel.state.value
        assertEquals(listOf("Movies", "Shows"), state.pinned.map { it.segment.title })
        assertEquals(listOf("Collections", "Shorts", "Kids", "Playlists"), state.more.map { it.segment.title })
        assertEquals("More", state.moreLabel)

        viewModel.onAction(LibraryTabAction.Select(5))
        assertEquals("Playlists", viewModel.state.value.moreLabel)
        assertTrue(viewModel.state.value.isMoreSelected)
        viewModel.clear()
    }

    @Test
    fun wideScreensAlsoPinCollections() = runViewModelTest {
        val viewModel = libraryTab()
        viewModel.onAction(LibraryTabAction.ChangeWidth(isWide = true))

        val state = viewModel.state.value
        assertEquals(listOf("Movies", "Shows", "Collections"), state.pinned.map { it.segment.title })
        assertEquals(listOf("Shorts", "Kids", "Playlists"), state.more.map { it.segment.title })
        viewModel.clear()
    }

    @Test
    fun favoritesNeedAServerThatKeepsThem() = runViewModelTest {
        val plex = testSession("plex", "Plex").copy(kind = SourceKind.Plex)
        val plexOnly = libraryTab(TestSources(plex))
        val both = libraryTab(TestSources(plex, office))

        assertFalse(plexOnly.state.value.hasFavorites)
        assertTrue(both.state.value.hasFavorites)
        plexOnly.clear()
        both.clear()
    }

    @Test
    fun selectionSurvivesAServerChange() = runViewModelTest {
        val viewModel = libraryTab()
        viewModel.onAction(LibraryTabAction.Select(4))

        sources.sessionStore.remove(office.sourceId)
        testScheduler.advanceUntilIdle()

        assertEquals("Kids", viewModel.state.value.segment?.title)
        viewModel.clear()
    }

    @Test
    fun segmentsOfAnsweringServersDoNotWaitForTheOthers() = runViewModelTest {
        val livingAnswer = Job()
        sources.connector.answersAfter[living.sourceId] = livingAnswer
        val viewModel = libraryTab()
        assertEquals(listOf("Movies", "Shows", "Collections"), viewModel.state.value.segments.map { it.title })
        assertEquals(listOf(office.sourceId), viewModel.state.value.segments.first().target.sources.map { it.sourceId })
        viewModel.onAction(LibraryTabAction.Select(2))

        livingAnswer.complete()
        testScheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf(living.sourceId, office.sourceId), state.segments.first().target.sources.map { it.sourceId })
        assertEquals("Collections", state.segment?.title)
        assertFalse(state.isLoading)
        viewModel.clear()
    }

    @Test
    fun aSlowServerKeepsItsSegmentsDuringARefresh() = runViewModelTest {
        val viewModel = libraryTab()
        val before = viewModel.state.value.segments
        sources.connector.answersAfter[living.sourceId] = Job()

        viewModel.onAction(LibraryTabAction.Refresh)
        testScheduler.advanceUntilIdle()

        assertEquals(before, viewModel.state.value.segments)
        viewModel.clear()
    }

    @Test
    fun refreshFillsTheTabOnceAServerIsBack() = runViewModelTest {
        sources.connector.failingSources[living.sourceId] = AppError.Unreachable
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable
        val viewModel = libraryTab()
        assertTrue(viewModel.state.value.segments.isEmpty())

        sources.connector.failingSources.clear()
        viewModel.onAction(LibraryTabAction.Refresh)
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.state.value.segments.isNotEmpty())
        viewModel.clear()
    }

    @Test
    fun theTabFillsWhenAServerIsReachedAgainElsewhere() = runViewModelTest {
        sources.connector.failingSources[living.sourceId] = AppError.Unreachable
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable
        val repository = DefaultLibraryRepository(sources.access, sources.sessionStore)
        val viewModel = LibraryTabViewModel(repository, layout, unified).also { testScheduler.advanceUntilIdle() }
        assertTrue(viewModel.state.value.segments.isEmpty())

        sources.connector.failingSources.clear()
        repository.libraries(living.sourceId)
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.state.value.segments.isNotEmpty())
        viewModel.clear()
    }

    @Test
    fun separateLibrariesEachGetTheirOwnSegment() = runViewModelTest {
        sources.connector.libraries[office.sourceId] = listOf(
            testLibrary(office.sourceId, "Movies"),
            testLibrary(office.sourceId, "TV").copy(type = LibraryType.Shows),
        )
        val viewModel = libraryTab()

        unified.setSeparatesLibraries(true)
        testScheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(
            listOf("Movies (Living room)", "TV", "Collections", "Shorts", "Kids", "Movies (Office)", "Playlists"),
            state.segments.map { it.title },
        )
        assertEquals(listOf(living.sourceId), state.segments.first().target.sources.map { it.sourceId })
        assertEquals(listOf("Movies (Living room)", "TV"), state.pinned.map { it.segment.title })
        viewModel.clear()
    }

    @Test
    fun aChosenServerShowsOnlyItsLibrariesAndIsSharedWithHome() = runViewModelTest {
        val viewModel = libraryTab()

        viewModel.onAction(LibraryTabAction.ChooseServer(office.sourceId.value))
        testScheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("Movies", "Shows", "Collections"), state.segments.map { it.title })
        assertEquals(listOf(office.sourceId), state.segments.first().target.sources.map { it.sourceId })
        assertEquals("Office", state.serverMenu?.label)
        assertEquals(office.sourceId.value, layout.server.value)
        viewModel.clear()
    }

    @Test
    fun posterShapeIsRememberedPerCategory() = runViewModelTest {
        val viewModel = libraryTab()

        viewModel.onAction(LibraryTabAction.SetPoster(RowPoster.Landscape))
        testScheduler.advanceUntilIdle()

        assertEquals(RowPoster.Landscape, viewModel.state.value.poster)
        viewModel.onAction(LibraryTabAction.Select(1))
        assertEquals(RowPoster.Auto, viewModel.state.value.poster)
        assertEquals(mapOf("Movies" to RowPoster.Landscape), DefaultUnifiedLibraryRepository(store).settings.value.posters)
        viewModel.clear()
    }

    private fun TestScope.libraryTab(sources: TestSources = this@LibraryTabViewModelTest.sources) =
        LibraryTabViewModel(DefaultLibraryRepository(sources.access, sources.sessionStore), layout, unified).also { testScheduler.advanceUntilIdle() }
}
