package studio.gooofy.arclight.features.library

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.VideoRange
import studio.gooofy.arclight.core.player.LibraryChanges
import studio.gooofy.arclight.core.model.Suggestion
import studio.gooofy.arclight.core.model.SuggestionReason
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.features.library.data.DefaultHomeLayoutRepository
import studio.gooofy.arclight.features.library.domain.HomeReadiness
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.domain.HomeRowSetting
import studio.gooofy.arclight.features.library.domain.RowPoster
import studio.gooofy.arclight.features.library.domain.HiddenItem
import studio.gooofy.arclight.features.library.presentation.HomeSection
import studio.gooofy.arclight.features.library.presentation.HomeSeeAll
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.features.library.presentation.HomeState
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testLibrary
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.ServerSection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val living = testSession("living", "Living room")
    private val office = testSession("office", "Office")
    private val sources = TestSources(living, office).apply {
        connector.libraries[living.sourceId] = listOf(testLibrary(living.sourceId, "Movies"))
        connector.libraries[office.sourceId] = listOf(testLibrary(office.sourceId, "Shows"))
    }

    @Test
    fun showsOneSectionPerServer() = runViewModelTest {
        val viewModel = homeViewModel()

        assertEquals(
            listOf(
                ServerSection(living.sourceId, "Living room", living.kind, sources.connector.libraries.getValue(living.sourceId)),
                ServerSection(office.sourceId, "Office", office.kind, sources.connector.libraries.getValue(office.sourceId)),
            ),
            viewModel.state.value.servers,
        )
        assertFalse(viewModel.state.value.isLoading)
        viewModel.clear()
    }

    @Test
    fun unreachableServerOnlyFailsItsOwnSection() = runViewModelTest {
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable

        val viewModel = homeViewModel()

        val (livingSection, officeSection) = viewModel.state.value.servers
        assertEquals(1, livingSection.libraries.size)
        assertEquals(AppError.Unreachable, officeSection.error)
        viewModel.clear()
    }

    @Test
    fun rowsOfAnsweringServersDoNotWaitForTheOthers() = runViewModelTest {
        val officeAnswer = Job()
        sources.connector.answersAfter[office.sourceId] = officeAnswer
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("resume", sourceId = living.sourceId))
        sources.connector.libraryRecentlyAdded[ItemId("Movies")] = listOf(testItem("film", sourceId = living.sourceId))
        sources.connector.unwatchedPicks[living.sourceId] = listOf(testItem("pick", sourceId = living.sourceId))

        val viewModel = homeViewModel()

        val waiting = viewModel.state.value
        assertEquals(listOf("resume"), waiting.continueWatching.map { it.id.value })
        assertEquals(listOf("Recently added in Movies"), waiting.itemRows.map { it.title })
        assertEquals(listOf("pick"), waiting.picks.map { it.item.id.value })
        assertEquals(listOf(false, true), waiting.servers.map { it.isConnecting })
        assertEquals(null, waiting.unreachableNotice)
        assertTrue(waiting.isLoading)

        officeAnswer.complete()
        testScheduler.advanceUntilIdle()

        val finished = viewModel.state.value
        assertEquals("Can't reach Office", finished.unreachableNotice)
        assertEquals(waiting.sections, finished.sections)
        assertFalse(finished.isLoading)
        viewModel.clear()
    }

    @Test
    fun aSlowServerKeepsItsRowsDuringARefresh() = runViewModelTest {
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("living", sourceId = living.sourceId))
        sources.connector.continueWatching[office.sourceId] = listOf(testItem("office", sourceId = office.sourceId))
        val viewModel = homeViewModel()
        sources.connector.answersAfter[office.sourceId] = Job()
        sources.connector.continueWatching[living.sourceId] = emptyList()

        viewModel.onAction(HomeAction.Refresh)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("office"), viewModel.state.value.continueWatching.map { it.id.value })
        viewModel.clear()
    }

    @Test
    fun everyServerIsListedBeforeItAnswers() = runViewModelTest {
        val repository = DefaultLibraryRepository(sources.access, sources.sessionStore)

        val viewModel = Unified(repository).run { HomeViewModel(repository, layout, titles, settings) }

        assertEquals(listOf("Living room" to true, "Office" to true), viewModel.state.value.servers.map { it.name to it.isConnecting })
        viewModel.clear()
    }

    @Test
    fun refreshReloadsLibraries() = runViewModelTest {
        val viewModel = homeViewModel()
        sources.connector.failingSources[office.sourceId] = AppError.Server(500)

        viewModel.onAction(HomeAction.Refresh)
        testScheduler.advanceUntilIdle()

        assertEquals(AppError.Server(500), viewModel.state.value.servers.last().error)
        viewModel.clear()
    }

    @Test
    fun removingServerDropsItsSection() = runViewModelTest {
        val viewModel = homeViewModel()

        viewModel.onAction(HomeAction.RemoveServer(living.sourceId))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(office.sourceId), viewModel.state.value.servers.map { it.sourceId })
        viewModel.clear()
    }

    @Test
    fun removingLastServerShowsEmptyState() = runViewModelTest {
        val viewModel = homeViewModel()

        viewModel.onAction(HomeAction.RemoveServer(living.sourceId))
        viewModel.onAction(HomeAction.RemoveServer(office.sourceId))
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.state.value.hasServers)
        assertTrue(viewModel.state.value.servers.isEmpty())
        viewModel.clear()
    }

    @Test
    fun continueWatchingMergesServersByLastPlayed() = runViewModelTest {
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("old", lastPlayedAt = Instant.parse("2026-12-01T20:00:00Z")))
        sources.connector.continueWatching[office.sourceId] = listOf(testItem("new", lastPlayedAt = Instant.parse("2026-12-10T20:00:00Z")))

        val viewModel = homeViewModel()

        assertEquals(listOf("new", "old"), viewModel.state.value.continueWatching.map { it.id.value })
        viewModel.clear()
    }

    @Test
    fun nextEpisodesFollowWhatIsInProgress() = runViewModelTest {
        sources.connector.continueWatching[living.sourceId] = listOf(
            testItem("started", positionSeconds = 60.0, type = MediaItemType.Episode, lastPlayedAt = Instant.parse("2026-12-05T00:00:00Z")),
            testItem("movie", positionSeconds = 30.0, lastPlayedAt = Instant.parse("2026-12-02T00:00:00Z")),
        )
        sources.connector.nextUp[living.sourceId] = listOf(testItem("started", type = MediaItemType.Episode), testItem("later", type = MediaItemType.Episode))

        val viewModel = homeViewModel()

        assertEquals(listOf("started", "movie", "later"), viewModel.state.value.continueWatching.map { it.id.value })
        viewModel.clear()
    }

    @Test
    fun hiddenItemsLeaveOnlyTheirAddedRow() = runViewModelTest {
        val marvel = HomeRow.Folder(living.sourceId.value, "marvel", "Marvel", isPlaylist = false)
        sources.connector.childrenByParent[ItemId("marvel")] = listOf(testItem("iron-man", sourceId = living.sourceId), testItem("thor", sourceId = living.sourceId))
        layout.save(listOf(HomeRowSetting(marvel)))
        val viewModel = homeViewModel()

        layout.setHidden(HiddenItem(marvel, living.sourceId.value, "iron-man"), isHidden = true)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("thor"), viewModel.state.value.sections.single().items.map { it.id.value })

        layout.setHidden(HiddenItem(marvel, living.sourceId.value, "iron-man"), isHidden = false)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("iron-man", "thor"), viewModel.state.value.sections.single().items.map { it.id.value })
        viewModel.clear()
    }

    @Test
    fun itemsHiddenFromBuiltInRowsComeBack() = runViewModelTest {
        val movie = testItem("movie", positionSeconds = 30.0, sourceId = living.sourceId)
        sources.connector.continueWatching[living.sourceId] = listOf(movie)
        layout.setHidden(HiddenItem(HomeRow.ContinueWatching, living.sourceId.value, "movie"), isHidden = true)

        val viewModel = homeViewModel()

        assertEquals(listOf(movie), viewModel.state.value.continueWatching)
        viewModel.clear()
    }

    @Test
    fun unreachableServersAreNamedInTheNotice() = runViewModelTest {
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable
        val viewModel = homeViewModel()
        assertEquals("Can't reach Office", viewModel.state.value.unreachableNotice)

        sources.connector.failingSources[living.sourceId] = AppError.Unreachable
        viewModel.onAction(HomeAction.Refresh)
        testScheduler.advanceUntilIdle()
        assertEquals("Can't reach 2 servers", viewModel.state.value.unreachableNotice)
        viewModel.clear()
    }

    @Test
    fun tryingAgainKeepsTheOffTheAirCardWhileItTunes() = runViewModelTest {
        sources.connector.failingSources[living.sourceId] = AppError.Unreachable
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable
        val viewModel = homeViewModel()
        assertTrue(viewModel.state.value.isOffTheAir)

        viewModel.onAction(HomeAction.Retry)
        testScheduler.runCurrent()
        assertTrue(viewModel.state.value.isRetrying)
        assertTrue(viewModel.state.value.isOffTheAir)

        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.state.value.isRetrying)
        assertTrue(viewModel.state.value.isOffTheAir)
        viewModel.clear()
    }

    @Test
    fun theToastLeavesOnItsOwnAndStaysAwayUntilTheOutageChanges() = runViewModelTest {
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("resume", sourceId = living.sourceId))
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable
        val viewModel = homeViewModel(settles = false)
        testScheduler.advanceTimeBy(1_000)
        assertEquals("Can't reach Office", viewModel.state.value.toastNotice)
        assertEquals(null, viewModel.state.value.outageNotice)

        testScheduler.advanceUntilIdle()
        assertEquals(null, viewModel.state.value.toastNotice)
        assertEquals("Can't reach Office", viewModel.state.value.outageNotice)

        viewModel.onAction(HomeAction.ChooseServer(living.sourceId.value))
        testScheduler.advanceUntilIdle()
        assertEquals(null, viewModel.state.value.outageNotice)
        viewModel.onAction(HomeAction.ChooseServer(null))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(HomeAction.Refresh)
        testScheduler.advanceTimeBy(1_000)
        assertEquals(null, viewModel.state.value.toastNotice)

        sources.connector.failingSources.remove(office.sourceId)
        viewModel.onAction(HomeAction.Refresh)
        testScheduler.advanceUntilIdle()
        assertEquals(null, viewModel.state.value.outageNotice)
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable
        viewModel.onAction(HomeAction.Refresh)
        testScheduler.advanceTimeBy(1_000)
        assertEquals("Can't reach Office", viewModel.state.value.toastNotice)

        viewModel.onAction(HomeAction.DismissNotice)
        assertEquals(null, viewModel.state.value.toastNotice)
        viewModel.clear()
    }

    @Test
    fun tryingAgainFromTheToastBringsItBackWhenTheServerIsStillOut() = runViewModelTest {
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("resume", sourceId = living.sourceId))
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable
        val viewModel = homeViewModel()

        viewModel.onAction(HomeAction.Retry)
        testScheduler.runCurrent()
        assertEquals(null, viewModel.state.value.toastNotice)

        testScheduler.advanceTimeBy(2_000)
        assertEquals("Can't reach Office", viewModel.state.value.toastNotice)
        viewModel.clear()
    }

    @Test
    fun choosingAnOfflineServerGoesOffTheAirWhileOthersAreStillLoading() = runViewModelTest {
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("resume", sourceId = living.sourceId))
        sources.connector.unwatchedPicks[living.sourceId] = listOf(testItem("pick", sourceId = living.sourceId))
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable
        val viewModel = homeViewModel()
        assertFalse(viewModel.state.value.isOffTheAir)
        sources.connector.answersAfter[living.sourceId] = Job()

        viewModel.onAction(HomeAction.ChooseServer(office.sourceId.value))
        testScheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.isLoading)
        assertEquals("Can't reach Office", state.offTheAirNotice)
        assertEquals(null, state.toastNotice)
        viewModel.clear()
    }

    @Test
    fun aNewServerShowsLoadingUntilItsRowsArrive() = runViewModelTest {
        sources.sessionStore.remove(office.sourceId)
        val answer = Job()
        sources.connector.answersAfter[living.sourceId] = answer
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("resume", sourceId = living.sourceId))
        val viewModel = homeViewModel()
        assertTrue(viewModel.state.value.isAwaitingRows)

        answer.complete()
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.state.value.isAwaitingRows)
        viewModel.clear()
    }

    @Test
    fun theFirstServerFromAnAccountShowsLoadingUntilItsRowsArrive() = runViewModelTest {
        sources.sessionStore.remove(living.sourceId)
        sources.sessionStore.remove(office.sourceId)
        val answer = Job()
        sources.connector.answersAfter[living.sourceId] = answer
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("resume", sourceId = living.sourceId))
        val viewModel = homeViewModel()
        assertFalse(viewModel.state.value.hasServers)

        sources.sessionStore.save(living)
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.state.value.isAwaitingRows)

        answer.complete()
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.state.value.sections.isNotEmpty())
        assertFalse(viewModel.state.value.isAwaitingRows)
        viewModel.clear()
    }

    @Test
    fun aServerComingBackIsAnnouncedBriefly() = runViewModelTest {
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable
        val viewModel = homeViewModel()

        sources.connector.failingSources.remove(office.sourceId)
        viewModel.onAction(HomeAction.Refresh)
        testScheduler.runCurrent()
        assertTrue(viewModel.state.value.isBackOnAir)

        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.state.value.isBackOnAir)
        viewModel.clear()
    }

    @Test
    fun theHomeIsReadyOnceItsFirstLoadFinishes() = runViewModelTest {
        val repository = DefaultLibraryRepository(sources.access, sources.sessionStore)
        val readiness = HomeReadiness()
        val viewModel = Unified(repository).run { HomeViewModel(repository, layout, titles, settings, readiness) }
        assertFalse(readiness.isReady.value)

        testScheduler.advanceUntilIdle()

        assertTrue(readiness.isReady.value)
        viewModel.clear()
    }

    @Test
    fun libraryChangesReloadTheHome() = runViewModelTest {
        val repository = DefaultLibraryRepository(sources.access, sources.sessionStore)
        val viewModel = Unified(repository).run { HomeViewModel(repository, layout, titles, settings) }.also { testScheduler.advanceUntilIdle() }
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("resume", positionSeconds = 30.0))

        repository.setPlayed(living.sourceId, ItemId("other"), played = true)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("resume"), viewModel.state.value.continueWatching.map { it.id.value })
        viewModel.clear()
    }

    @Test
    fun playingATitleReloadsTheHome() = runViewModelTest {
        val changes = LibraryChanges()
        val repository = DefaultLibraryRepository(sources.access, sources.sessionStore, changes)
        val viewModel = Unified(repository).run { HomeViewModel(repository, layout, titles, settings) }.also { testScheduler.advanceUntilIdle() }
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("played", positionSeconds = 30.0))

        changes.changed(ItemId("played"))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("played"), viewModel.state.value.continueWatching.map { it.id.value })
        viewModel.clear()
    }

    @Test
    fun recentlyAddedHasARowPerLibraryNewestFirst() = runViewModelTest {
        sources.connector.libraries[office.sourceId] = listOf(testLibrary(office.sourceId, "Movies"), testLibrary(office.sourceId, "Shows"))
        sources.connector.libraryRecentlyAdded[ItemId("Movies")] = listOf(
            testItem("a", addedAt = Instant.parse("2026-12-02T00:00:00Z")),
            testItem("b", addedAt = Instant.parse("2026-12-05T00:00:00Z")),
        )

        val viewModel = homeViewModel()

        val rows = viewModel.state.value.itemRows
        assertEquals(listOf("Recently added in Movies"), rows.map { it.title })
        assertEquals(listOf("b", "a"), rows.single().items.map { it.id.value })
        val seeAll = rows.single().seeAll as HomeSeeAll.Browse
        assertEquals("Recently added in Movies", seeAll.title)
        assertEquals(ItemSort(SortField.DateAdded), seeAll.target.defaultSort)
        assertEquals(2, seeAll.target.sources.size)
        viewModel.clear()
    }

    @Test
    fun savedLayoutOrdersAndHidesRows() = runViewModelTest {
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("resume"))
        sources.connector.libraries[living.sourceId] = listOf(testLibrary(living.sourceId, "Movies"))
        sources.connector.libraryRecentlyAdded[ItemId("Movies")] = listOf(testItem("new"))
        layout.save(listOf(HomeRowSetting(HomeRow.RecentlyAdded("Movies")), HomeRowSetting(HomeRow.ContinueWatching, shown = false)))

        val viewModel = homeViewModel()

        assertEquals(listOf(HomeSection.Items::class), viewModel.state.value.sections.map { it::class })
        viewModel.clear()
    }

    @Test
    fun filteredRowShowsNewestMatchingItems() = runViewModelTest {
        sources.connector.childrenByParent[ItemId("Movies")] = listOf(
            testItem("old", addedAt = Instant.parse("2026-12-01T00:00:00Z")),
            testItem("new", addedAt = Instant.parse("2026-12-09T00:00:00Z")),
        )
        val filters = ItemFilters(ranges = setOf(VideoRange.DolbyVision))
        layout.save(listOf(HomeRowSetting(HomeRow.Filtered("Movies", filters))))

        val viewModel = homeViewModel()

        val row = viewModel.state.value.itemRows.first()
        assertEquals("Dolby Vision in Movies", row.title)
        assertEquals(listOf("new", "old"), row.items.map { it.id.value })
        assertEquals(filters, sources.connector.itemQueries.first { it.parentId == ItemId("Movies") }.filters)
        viewModel.clear()
    }

    @Test
    fun collectionRowShowsItsItems() = runViewModelTest {
        sources.connector.childrenByParent[ItemId("marvel")] = listOf(testItem("iron-man"))
        layout.save(listOf(HomeRowSetting(HomeRow.Folder(living.sourceId.value, "marvel", "Marvel", isPlaylist = false))))

        val viewModel = homeViewModel()

        val row = viewModel.state.value.itemRows.first()
        assertEquals("Marvel", row.title)
        assertEquals(listOf("iron-man"), row.items.map { it.id.value })
        viewModel.clear()
    }

    @Test
    fun rowsForRemovedServersAreSkipped() = runViewModelTest {
        layout.save(listOf(HomeRowSetting(HomeRow.Folder("gone", "marvel", "Marvel", isPlaylist = false))))

        val viewModel = homeViewModel()

        assertTrue(viewModel.state.value.itemRows.none { it.title == "Marvel" })
        viewModel.clear()
    }

    private val layout = DefaultHomeLayoutRepository(InMemoryPreferenceStore())

    @Test
    fun picksUnwatchedTitlesFromEveryServerWithWhatToPlay() = runViewModelTest {
        val show = testItem("show", type = MediaItemType.Series, sourceId = office.sourceId)
        val episode = testItem("show-e1", type = MediaItemType.Episode, sourceId = office.sourceId)
        sources.connector.unwatchedPicks[living.sourceId] = listOf(testItem("film", sourceId = living.sourceId))
        sources.connector.unwatchedPicks[office.sourceId] = listOf(show)
        sources.connector.seriesNextUp[show.id] = listOf(episode)

        val viewModel = homeViewModel()

        val targets = viewModel.state.value.picks.associate { it.item.id.value to it.playTarget?.id?.value }
        assertEquals(mapOf("film" to "film", "show" to "show-e1"), targets)
        viewModel.clear()
    }

    @Test
    fun changedArtworkShowsOnTheSamePick() = runViewModelTest {
        val suggestion = Suggestion(SuggestionReason.Watched, "Fjord")
        val film = testItem("film", sourceId = living.sourceId).copy(suggestion = suggestion)
        sources.connector.unwatchedPicks[living.sourceId] = listOf(film)
        val changes = LibraryChanges()
        val repository = DefaultLibraryRepository(sources.access, sources.sessionStore, changes)
        val viewModel = Unified(repository).run { HomeViewModel(repository, layout, titles, settings) }.also { testScheduler.advanceUntilIdle() }
        sources.connector.items[film.id] = film.copy(backdropUrl = "new", suggestion = null)

        changes.changed(film.id)
        testScheduler.advanceUntilIdle()

        val pick = viewModel.state.value.picks.single().item
        assertEquals("new" to suggestion, pick.backdropUrl to pick.suggestion)
        viewModel.clear()
    }

    @Test
    fun refreshKeepsTheSamePicks() = runViewModelTest {
        sources.connector.unwatchedPicks[living.sourceId] = listOf(testItem("film", sourceId = living.sourceId))
        val viewModel = homeViewModel()
        sources.connector.unwatchedPicks[living.sourceId] = listOf(testItem("other", sourceId = living.sourceId))

        viewModel.onAction(HomeAction.Refresh)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("film"), viewModel.state.value.picks.map { it.item.id.value })
        viewModel.clear()
    }

    @Test
    fun theCarouselCanShowContinueWatching() = runViewModelTest {
        sources.connector.unwatchedPicks[living.sourceId] = listOf(testItem("film", sourceId = living.sourceId))
        val viewModel = homeViewModel()
        assertEquals(listOf("film"), viewModel.state.value.carouselPicks(resumes = true).map { it.item.id.value })

        sources.connector.continueWatching[living.sourceId] = listOf(testItem("started", sourceId = living.sourceId))
        viewModel.onAction(HomeAction.Refresh)
        testScheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("started"), state.carouselPicks(resumes = true).map { it.playTarget?.id?.value })
        assertEquals(listOf("film"), state.carouselPicks(resumes = false).map { it.item.id.value })
        assertEquals(listOf("started"), state.continueWatching.map { it.id.value })
        viewModel.clear()
    }

    @Test
    fun choosingAServerShowsOnlyItsRows() = runViewModelTest {
        sources.connector.libraryRecentlyAdded[ItemId("Movies")] = listOf(testItem("film"))
        sources.connector.libraryRecentlyAdded[ItemId("Shows")] = listOf(testItem("show", type = MediaItemType.Series))
        val viewModel = homeViewModel()

        viewModel.onAction(HomeAction.ChooseServer(office.sourceId.value))
        testScheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("Recently added in Shows"), state.itemRows.map { it.title })
        assertEquals(listOf("All", "Living room", "Office"), state.serverMenu?.options?.map { it.name })
        assertEquals("Office", state.serverMenu?.label)
        assertEquals(2, state.servers.size)
        viewModel.clear()
    }

    @Test
    fun aSingleServerHasNoServerMenu() = runViewModelTest {
        sources.sessionStore.remove(office.sourceId)
        layout.chooseServer(office.sourceId.value)

        val viewModel = homeViewModel()

        assertEquals(null, viewModel.state.value.serverMenu)
        assertEquals(listOf(living.sourceId), viewModel.state.value.servers.map { it.sourceId })
        viewModel.clear()
    }

    @Test
    fun rowsOfMoviesUsePostersAndOtherVideosAreWide() = runViewModelTest {
        sources.connector.libraryRecentlyAdded[ItemId("Movies")] = listOf(testItem("film"))
        sources.connector.libraryRecentlyAdded[ItemId("Shows")] = listOf(testItem("clip", type = MediaItemType.Video))
        layout.save(listOf(HomeRowSetting(HomeRow.RecentlyAdded("Movies"), poster = RowPoster.Landscape)))

        val viewModel = homeViewModel()

        assertEquals(mapOf("Recently added in Movies" to true, "Recently added in Shows" to true), viewModel.state.value.itemRows.associate { it.title to it.isLandscape })
        layout.save(listOf(HomeRowSetting(HomeRow.RecentlyAdded("Movies"))))
        testScheduler.advanceUntilIdle()
        assertEquals(false, viewModel.state.value.itemRows.first { it.title == "Recently added in Movies" }.isLandscape)
        viewModel.clear()
    }

    @Test
    fun removingAServerDropsItsTitlesBeforeReloading() = runViewModelTest {
        sources.connector.continueWatching[living.sourceId] = listOf(testItem("living", sourceId = living.sourceId))
        sources.connector.continueWatching[office.sourceId] = listOf(testItem("office", sourceId = office.sourceId))
        sources.connector.unwatchedPicks[living.sourceId] = listOf(testItem("pick", sourceId = living.sourceId))
        val viewModel = homeViewModel()
        val shown = mutableListOf<HomeState>()
        val watching = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect(shown::add) }

        sources.sessionStore.remove(living.sourceId)
        testScheduler.advanceUntilIdle()

        val dropped = shown.first { it.continueWatching.map { item -> item.id.value } == listOf("office") && it.picks.isEmpty() }
        assertTrue(dropped.isLoading)
        watching.cancel()
        viewModel.clear()
    }

    private fun TestScope.homeViewModel(settles: Boolean = true) =
        DefaultLibraryRepository(sources.access, sources.sessionStore).let { Unified(it).run { HomeViewModel(it, layout, titles, settings) } }.also { if (settles) testScheduler.advanceUntilIdle() }
}

private val HomeState.continueWatching: List<MediaItem>
    get() = sections.filterIsInstance<HomeSection.ContinueWatching>().singleOrNull()?.items.orEmpty()

private val HomeState.itemRows: List<HomeSection.Items>
    get() = sections.filterIsInstance<HomeSection.Items>()
