package studio.gooofy.arclight.features.library

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.player.ListedTitle
import studio.gooofy.arclight.core.player.TitleList
import studio.gooofy.arclight.core.player.TitleLists
import studio.gooofy.arclight.core.player.WatchHistory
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
import studio.gooofy.arclight.features.library.domain.ListedTitles
import studio.gooofy.arclight.features.library.presentation.AddHomeRowAction
import studio.gooofy.arclight.features.library.presentation.AddHomeRowViewModel
import studio.gooofy.arclight.features.library.presentation.HomeLayoutViewModel
import studio.gooofy.arclight.features.library.presentation.HomeSection
import studio.gooofy.arclight.features.library.presentation.HomeSeeAll
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.ItemMenu
import studio.gooofy.arclight.features.library.presentation.ItemMenuAction
import studio.gooofy.arclight.features.library.presentation.ItemMenuEntry
import studio.gooofy.arclight.features.library.presentation.ItemMenuViewModel
import studio.gooofy.arclight.features.library.presentation.TitleListViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TitleListsTest {
    private val home = testSession("home")
    private val away = testSession("away")
    private val sources = TestSources(home, away).apply {
        connector.libraries[home.sourceId] = listOf(testLibrary(home.sourceId))
        connector.titles[home.sourceId] = listOf(film("alien", home.sourceId), film("dune", home.sourceId), show("lost", home.sourceId))
        connector.titles[away.sourceId] = listOf(film("dune", away.sourceId))
    }
    private val repository = DefaultLibraryRepository(sources.access, sources.sessionStore)
    private val unified = Unified(repository)
    private val layout = DefaultHomeLayoutRepository(InMemoryPreferenceStore())
    private val lists = FakeTitleLists()
    private val listed = ListedTitles(repository, lists, unified.titles)
    private val watchlist = HomeRow.Listed("watchlist", "Trakt watchlist")

    @Test
    fun homeShowsListedTitlesOnTheServersInListOrder() = runViewModelTest {
        val viewModel = home()

        val section = viewModel.section()
        assertEquals("Trakt watchlist", section.title)
        assertEquals(listOf("dune", "lost", "alien"), section.items.map { it.id.value })
        assertEquals(1, section.items.first().copies.size)
        assertEquals(HomeSeeAll.Listed(watchlist), section.seeAll)
        viewModel.clear()
    }

    @Test
    fun aListThatCantLoadLeavesTheRestOfHomeAlone() = runViewModelTest {
        lists.failure = AppError.Unreachable
        sources.connector.libraryRecentlyAdded[ItemId("Movies")] = listOf(film("alien", home.sourceId))
        val viewModel = home()

        assertEquals(listOf<HomeRow>(HomeRow.RecentlyAdded("Movies")), viewModel.state.value.sections.map { it.row })
        viewModel.clear()
    }

    @Test
    fun aChangedListReloadsHome() = runViewModelTest {
        val viewModel = home()

        lists.titles = listOf(ListedTitle(MediaItemType.Movie, mapOf("imdb" to "tt-alien")))
        lists.changes.emit(Unit)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("alien"), viewModel.section().items.map { it.id.value })
        viewModel.clear()
    }

    @Test
    fun theEditorCountsWhatIsOnTheServers() = runViewModelTest {
        layout.save(listOf(HomeRowSetting(watchlist)))
        val viewModel = HomeLayoutViewModel(repository, layout, listed).also { testScheduler.advanceUntilIdle() }

        val row = viewModel.state.value.rows.first()
        assertEquals("3 of 4 on your servers", row.subtitle)
        assertTrue(row.isRemovable)
        viewModel.clear()
    }

    @Test
    fun aListAddedWhileTheEditorIsOpenIsCountedToo() = runViewModelTest {
        val viewModel = HomeLayoutViewModel(repository, layout, listed).also { testScheduler.advanceUntilIdle() }

        layout.save(listOf(HomeRowSetting(watchlist)))
        testScheduler.advanceUntilIdle()

        assertEquals("3 of 4 on your servers", viewModel.state.value.rows.first().subtitle)
        viewModel.clear()
    }

    @Test
    fun listsCanBeAddedAsRowsAndSurviveSaving() = runViewModelTest {
        val store = InMemoryPreferenceStore()
        val viewModel = AddHomeRowViewModel(repository, DefaultHomeLayoutRepository(store), lists).also { testScheduler.advanceUntilIdle() }

        viewModel.onAction(AddHomeRowAction.AddList(viewModel.state.value.lists.single()))

        assertEquals(watchlist, DefaultHomeLayoutRepository(store).saved.value?.last()?.row)
        viewModel.clear()
    }

    @Test
    fun theFullListShowsEveryTitleAndTheCount() = runViewModelTest {
        val viewModel = TitleListViewModel("watchlist", repository, listed, lists).also { testScheduler.advanceUntilIdle() }

        assertEquals(3, viewModel.state.value.items.size)
        assertEquals("3 of 4 on your servers", viewModel.state.value.countLabel)
        viewModel.clear()
    }

    @Test
    fun markingFromTheMenuAndUndoingReachTheWatchHistory() = runViewModelTest {
        val history = RecordingWatchHistory()
        val viewModel = ItemMenuViewModel(repository, layout, unified.finder, history)

        viewModel.onAction(ItemMenuAction.Select(ItemMenu(film("alien", home.sourceId)), ItemMenuEntry.MarkWatched))
        testScheduler.runCurrent()
        viewModel.onAction(ItemMenuAction.Undo)
        testScheduler.runCurrent()

        assertEquals(listOf("alien" to true, "alien" to false), history.marks)
        viewModel.clear()
    }

    private fun TestScope.home(): HomeViewModel {
        layout.save(listOf(HomeRowSetting(watchlist)))
        return HomeViewModel(repository, layout, ProAccess.Unlocked, unified.titles, unified.settings, lists = lists).also { testScheduler.advanceUntilIdle() }
    }

    private fun HomeViewModel.section() = state.value.sections.filterIsInstance<HomeSection.Items>().first { it.row == watchlist }

    private fun film(id: String, source: SourceId) = testItem(id, sourceId = source, providerIds = mapOf("imdb" to "tt-$id"))

    private fun show(id: String, source: SourceId) = testItem(id, sourceId = source, type = MediaItemType.Series, providerIds = mapOf("tvdb" to "tv-$id"))
}

private class FakeTitleLists : TitleLists {
    var failure: AppError? = null
    var titles = listOf(
        ListedTitle(MediaItemType.Movie, mapOf("imdb" to "tt-dune")),
        ListedTitle(MediaItemType.Series, mapOf("tvdb" to "tv-lost", "imdb" to "tt-other")),
        ListedTitle(MediaItemType.Movie, mapOf("imdb" to "tt-missing")),
        ListedTitle(MediaItemType.Movie, mapOf("imdb" to "tt-alien")),
    )

    override val changes = MutableSharedFlow<Unit>()

    override suspend fun lists() = listOf(TitleList("watchlist", "Trakt watchlist"))

    override suspend fun titles(listId: String): List<ListedTitle> {
        failure?.let { throw AppException(it) }
        return titles
    }
}

private class RecordingWatchHistory : WatchHistory by WatchHistory.None {
    val marks = mutableListOf<Pair<String, Boolean>>()

    override fun marked(items: List<MediaItem>, played: Boolean) {
        marks += items.map { it.id.value to played }
    }
}
