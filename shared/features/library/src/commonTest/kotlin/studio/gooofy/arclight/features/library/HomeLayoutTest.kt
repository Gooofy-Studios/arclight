package studio.gooofy.arclight.features.library

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Resolution
import studio.gooofy.arclight.core.model.VideoRange
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testLibrary
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultHomeLayoutRepository
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.domain.HomeRowSetting
import studio.gooofy.arclight.features.library.domain.RowPoster
import studio.gooofy.arclight.features.library.presentation.AddHomeRowAction
import studio.gooofy.arclight.features.library.presentation.AddHomeRowEffect
import studio.gooofy.arclight.features.library.presentation.AddHomeRowViewModel
import studio.gooofy.arclight.features.library.presentation.FilterGroupKind
import studio.gooofy.arclight.features.library.presentation.HomeLayoutAction
import studio.gooofy.arclight.features.library.presentation.HomeLayoutViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeLayoutTest {
    private val home = testSession("home", "Home server")
    private val sources = TestSources(home).apply {
        connector.libraries[home.sourceId] = listOf(testLibrary(home.sourceId, "Movies"))
    }
    private val repository = DefaultLibraryRepository(sources.access, sources.sessionStore)
    private val layout = DefaultHomeLayoutRepository(InMemoryPreferenceStore())

    @Test
    fun editorListsDefaultRowsWithTheirServers() = runViewModelTest {
        val viewModel = editor()

        val rows = viewModel.state.value.rows
        assertEquals(listOf("Continue watching", "Recently added in Movies"), rows.map { it.title })
        assertEquals("Home server", rows.last().subtitle)
        viewModel.clear()
    }

    @Test
    fun movingAndHidingRowsIsSaved() = runViewModelTest {
        val viewModel = editor()

        viewModel.onAction(HomeLayoutAction.Move(from = 1, to = 0))
        viewModel.onAction(HomeLayoutAction.SetShown(index = 1, shown = false))

        val movies = HomeRow.RecentlyAdded("Movies")
        assertEquals(
            listOf(HomeRowSetting(movies), HomeRowSetting(HomeRow.ContinueWatching, shown = false)),
            layout.saved.value?.take(2),
        )
        assertEquals("Recently added in Movies", viewModel.state.value.rows.first().title)
        viewModel.clear()
    }

    @Test
    fun posterShapeIsSavedPerRow() = runViewModelTest {
        val viewModel = editor()

        viewModel.onAction(HomeLayoutAction.SetPoster(index = 1, poster = RowPoster.Landscape))

        assertEquals(RowPoster.Landscape, layout.saved.value?.get(1)?.poster)
        assertEquals("Posters: Landscape", viewModel.state.value.rows[1].posterLabel)
        assertFalse(viewModel.state.value.rows.first().choosesPoster)
        viewModel.clear()
    }

    @Test
    fun onlyAddedRowsCanBeRemoved() = runViewModelTest {
        layout.save(listOf(HomeRowSetting(HomeRow.Folder(home.sourceId.value, "marvel", "Marvel", isPlaylist = false))))
        val viewModel = editor()

        viewModel.onAction(HomeLayoutAction.Remove(0))
        viewModel.onAction(HomeLayoutAction.Remove(0))

        assertEquals(HomeRow.ContinueWatching, layout.saved.value?.first()?.row)
        assertTrue(viewModel.state.value.rows.none { it.title == "Marvel" })
        assertFalse(viewModel.state.value.rows.first().isRemovable)
        viewModel.clear()
    }

    @Test
    fun newLibrariesJoinASavedLayout() = runViewModelTest {
        layout.save(listOf(HomeRowSetting(HomeRow.ContinueWatching)))
        sources.connector.libraries[home.sourceId] = listOf(testLibrary(home.sourceId, "Movies"), testLibrary(home.sourceId, "Anime"))

        val viewModel = editor()

        assertEquals("Recently added in Anime", viewModel.state.value.rows.last().title)
        viewModel.clear()
    }

    @Test
    fun addingAFilteredRowNeedsAFilter() = runViewModelTest {
        sources.connector.genres[ItemId("Movies")] = listOf("Comedy")
        val viewModel = addRow()

        viewModel.onAction(AddHomeRowAction.ChooseLibrary(viewModel.state.value.libraries.single()))
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.state.value.draft!!.canAdd)

        viewModel.onAction(AddHomeRowAction.ToggleFilter(FilterGroupKind.Picture, Resolution.entries.size + VideoRange.entries.indexOf(VideoRange.DolbyVision)))
        assertEquals("Dolby Vision in Movies", viewModel.state.value.draft!!.title)
        viewModel.onAction(AddHomeRowAction.AddFiltered)

        assertEquals(AddHomeRowEffect.Added, viewModel.effects.first())
        assertEquals(HomeRow.Filtered("Movies", ItemFilters(ranges = setOf(VideoRange.DolbyVision))), layout.saved.value?.last()?.row)
        viewModel.clear()
    }

    @Test
    fun collectionsCanBeAddedAsRows() = runViewModelTest {
        sources.connector.childrenByParent[ItemId("Movies")] = listOf(testItem("marvel", type = MediaItemType.Collection, title = "Marvel", sourceId = home.sourceId))
        val viewModel = addRow()

        val collection = viewModel.state.value.collections.single()
        viewModel.onAction(AddHomeRowAction.AddFolder(collection))

        assertEquals(HomeRow.Folder(home.sourceId.value, "marvel", "Marvel", isPlaylist = false), layout.saved.value?.last()?.row)
        viewModel.clear()
    }

    private fun TestScope.editor() = HomeLayoutViewModel(repository, layout).also { testScheduler.advanceUntilIdle() }

    private fun TestScope.addRow() = AddHomeRowViewModel(repository, layout).also { testScheduler.advanceUntilIdle() }
}
