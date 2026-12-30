package studio.gooofy.arclight.features.library

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.ArtworkOption
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.UserData
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultHomeLayoutRepository
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.domain.HiddenItem
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.presentation.ItemMenu
import studio.gooofy.arclight.features.library.presentation.ItemMenuAction
import studio.gooofy.arclight.features.library.presentation.ItemMenuEntry
import studio.gooofy.arclight.features.library.presentation.ItemMenuViewModel
import studio.gooofy.arclight.features.library.presentation.ItemNotice
import studio.gooofy.arclight.features.library.presentation.WatchPrompt
import studio.gooofy.arclight.features.library.presentation.resolution

class ItemMenuViewModelTest {
    private val session = testSession()
    private val sources = TestSources(session)
    private val layout = DefaultHomeLayoutRepository(InMemoryPreferenceStore())
    private val movie = testItem("dune", sourceId = session.sourceId, title = "Dune")
    private val marvel = HomeRow.Folder(session.sourceId.value, "marvel", "Marvel", isPlaylist = false)

    @Test
    fun movieMenuMatchesTheDesign() {
        val menu = ItemMenu(movie, marvel)

        assertEquals(
            listOf("Play", "Mark as watched", "Add to collection", "Add to favorites", "Show details", "Remove from Marvel"),
            menu.entries.map(menu::label),
        )
    }

    @Test
    fun onlyAddedRowsOfferRemoval() {
        assertTrue(ItemMenuEntry.RemoveFromRow !in ItemMenu(movie, HomeRow.RecentlyAdded("Movies")).entries)
        assertTrue(ItemMenuEntry.RemoveFromRow !in ItemMenu(movie, HomeRow.ContinueWatching).entries)
    }

    @Test
    fun menuReflectsWatchedAndFavoriteStateAndSkipsRowOutsideHome() {
        val watched = movie.copy(userData = movie.userData.copy(played = true, isFavorite = true))
        val series = testItem("show", type = MediaItemType.Series)

        assertEquals(
            listOf(ItemMenuEntry.Play, ItemMenuEntry.MarkUnwatched, ItemMenuEntry.AddToCollection, ItemMenuEntry.RemoveFromFavorites, ItemMenuEntry.ShowDetails),
            ItemMenu(watched).entries,
        )
        assertEquals(listOf(ItemMenuEntry.MarkWatched, ItemMenuEntry.AddToFavorites, ItemMenuEntry.ShowDetails), ItemMenu(series).entries)
    }

    @Test
    fun markingWatchedShowsANoticeThatCanBeUndone() = runViewModelTest {
        val viewModel = itemMenu()

        viewModel.onAction(ItemMenuAction.Select(ItemMenu(movie), ItemMenuEntry.MarkWatched))
        testScheduler.runCurrent()
        assertEquals(ItemNotice("Marked as watched", canUndo = true), viewModel.state.value.notice)

        viewModel.onAction(ItemMenuAction.Undo)
        testScheduler.runCurrent()
        assertEquals(listOf(ItemId("dune") to true, ItemId("dune") to false), sources.connector.playedChanges)
        assertNull(viewModel.state.value.notice)
        viewModel.clear()
    }

    @Test
    fun finishingARewatchKeepsTheTitleWatched() = runViewModelTest {
        val rewatched = movie.copy(userData = movie.userData.copy(played = true, positionSeconds = 600.0))
        val viewModel = itemMenu()
        assertTrue(ItemMenu(rewatched).entries.containsAll(listOf(ItemMenuEntry.MarkWatched, ItemMenuEntry.MarkUnwatched)))

        viewModel.onAction(ItemMenuAction.Select(ItemMenu(rewatched), ItemMenuEntry.MarkWatched))
        testScheduler.runCurrent()
        assertEquals(ItemNotice("Marked as watched", canUndo = false), viewModel.state.value.notice)

        viewModel.onAction(ItemMenuAction.Undo)
        testScheduler.runCurrent()
        assertEquals(listOf(ItemId("dune") to true), sources.connector.playedChanges)
        viewModel.clear()
    }

    @Test
    fun markingAnEpisodeWatchedOffersTheUnwatchedOnesBeforeIt() = runViewModelTest {
        val (first, second, third) = episodes(played = false)
        val viewModel = itemMenu()

        viewModel.onAction(ItemMenuAction.Select(ItemMenu(third), ItemMenuEntry.MarkWatched))
        testScheduler.runCurrent()
        assertEquals(WatchPrompt(third, played = true, others = listOf(first, second)), viewModel.state.value.watchPrompt)
        assertEquals("2 episodes before this one aren't watched yet.", viewModel.state.value.watchPrompt?.message)

        viewModel.onAction(ItemMenuAction.AnswerWatchPrompt(includeOthers = true))
        testScheduler.runCurrent()
        assertEquals(listOf("e1", "e2", "e3").map { ItemId(it) to true }, sources.connector.playedChanges)
        assertEquals(ItemNotice("Marked 3 episodes as watched", canUndo = true), viewModel.state.value.notice)
        viewModel.clear()
    }

    @Test
    fun unmarkingAnEpisodeCanUnmarkJustThatOne() = runViewModelTest {
        val (first, _, _) = episodes(played = true)
        val viewModel = itemMenu()

        viewModel.onAction(ItemMenuAction.Select(ItemMenu(first), ItemMenuEntry.MarkUnwatched))
        testScheduler.runCurrent()
        assertEquals("Mark all 3 as unwatched", viewModel.state.value.watchPrompt?.allLabel)

        viewModel.onAction(ItemMenuAction.AnswerWatchPrompt(includeOthers = false))
        testScheduler.runCurrent()
        assertEquals(listOf(ItemId("e1") to false), sources.connector.playedChanges)
        viewModel.clear()
    }

    private fun episodes(played: Boolean): List<MediaItem> {
        val episodes = (1..3).map { number ->
            testItem("e$number", sourceId = session.sourceId, type = MediaItemType.Episode, details = MediaDetails(seriesId = ItemId("show")))
                .copy(seasonNumber = 1, episodeNumber = number, userData = UserData(played = played, positionSeconds = 0.0))
        }
        sources.connector.seasonEpisodes[ItemId("s1")] = episodes
        return episodes
    }

    @Test
    fun noticesGoAwayOnTheirOwn() = runViewModelTest {
        val viewModel = itemMenu()

        viewModel.onAction(ItemMenuAction.Select(ItemMenu(movie), ItemMenuEntry.AddToFavorites))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(ItemId("dune") to true), sources.connector.favoriteChanges)
        assertNull(viewModel.state.value.notice)
        viewModel.clear()
    }

    @Test
    fun removingFromARowHidesItThere() = runViewModelTest {
        val viewModel = itemMenu()
        viewModel.onAction(ItemMenuAction.Select(ItemMenu(movie, marvel), ItemMenuEntry.RemoveFromRow))
        testScheduler.runCurrent()

        assertEquals(setOf(HiddenItem(marvel, session.sourceId.value, "dune")), layout.hidden.value)
        assertEquals("Removed from Marvel", viewModel.state.value.notice?.text)
        viewModel.onAction(ItemMenuAction.Undo)
        testScheduler.runCurrent()
        assertTrue(layout.hidden.value.isEmpty())
        viewModel.clear()
    }

    @Test
    fun addingToACollectionListsTheServersCollections() = runViewModelTest {
        sources.connector.children = listOf(testItem("saga", type = MediaItemType.Collection, title = "Villeneuve"))
        val viewModel = itemMenu()

        viewModel.onAction(ItemMenuAction.Select(ItemMenu(movie), ItemMenuEntry.AddToCollection))
        testScheduler.runCurrent()
        val picker = viewModel.state.value.picker!!
        assertEquals(listOf("Villeneuve"), picker.collections.map { it.title })
        assertEquals(setOf(MediaItemType.Collection), sources.connector.itemQueries.last().itemTypes)

        viewModel.onAction(ItemMenuAction.PickCollection(picker.collections.single()))
        testScheduler.runCurrent()
        assertEquals(listOf(ItemId("saga") to ItemId("dune")), sources.connector.collectionAdds)
        assertEquals(ItemNotice("Added to Villeneuve"), viewModel.state.value.notice)
        assertNull(viewModel.state.value.picker)
        viewModel.clear()
    }

    @Test
    fun newCollectionsNeedAName() = runViewModelTest {
        val viewModel = itemMenu()
        viewModel.onAction(ItemMenuAction.Select(ItemMenu(movie), ItemMenuEntry.AddToCollection))

        viewModel.onAction(ItemMenuAction.CreateCollection("  "))
        viewModel.onAction(ItemMenuAction.CreateCollection(" Dune saga "))
        testScheduler.runCurrent()

        assertEquals(listOf<Pair<String, ItemId?>>("Dune saga" to ItemId("dune")), sources.connector.createdCollections)
        viewModel.clear()
    }

    @Test
    fun failuresShowTheServerMessage() = runViewModelTest {
        sources.connector.failure = AppError.Unreachable
        val viewModel = itemMenu()

        viewModel.onAction(ItemMenuAction.Select(ItemMenu(movie), ItemMenuEntry.MarkWatched))
        testScheduler.runCurrent()

        assertEquals(ItemNotice(AppError.Unreachable.userMessage), viewModel.state.value.notice)
        viewModel.clear()
    }

    @Test
    fun onlyAdministratorsAreOfferedArtworkChanges() = runViewModelTest {
        val asGuest = itemMenu()
        assertTrue(ItemMenuEntry.ChangeArtwork !in asGuest.state.value.menu(movie, row = null).entries)
        asGuest.clear()

        sources.connector.artworkEditors += session.sourceId
        val asAdministrator = itemMenu()

        assertTrue(ItemMenuEntry.ChangeArtwork in asAdministrator.state.value.menu(movie, row = null).entries)
        assertTrue(ItemMenuEntry.ChangeArtwork !in asAdministrator.state.value.menu(testItem("e", type = MediaItemType.Episode), row = null).entries)
        asAdministrator.clear()
    }

    @Test
    fun pickedArtworkIsAppliedOnlyOnceConfirmed() = runViewModelTest {
        val viewModel = artworkPicker()
        viewModel.onAction(ItemMenuAction.SelectArtworkKind(ArtworkKind.Logo))
        testScheduler.runCurrent()
        viewModel.onAction(ItemMenuAction.SelectArtwork(logo))
        testScheduler.runCurrent()
        assertEquals(emptyList(), sources.connector.artworkChanges)

        viewModel.onAction(ItemMenuAction.ApplyArtwork)
        testScheduler.runCurrent()

        assertEquals(listOf(Triple(movie.id, ArtworkKind.Logo, logo)), sources.connector.artworkChanges)
        assertNull(viewModel.state.value.artworkPicker)
        assertEquals(ItemNotice("Logo changed"), viewModel.state.value.notice)
        viewModel.clear()
    }

    @Test
    fun switchingTheKindClearsThePick() = runViewModelTest {
        val viewModel = artworkPicker()
        viewModel.onAction(ItemMenuAction.SelectArtwork(poster))

        viewModel.onAction(ItemMenuAction.SelectArtworkKind(ArtworkKind.Backdrop))
        testScheduler.runCurrent()
        viewModel.onAction(ItemMenuAction.ApplyArtwork)
        testScheduler.runCurrent()

        assertEquals(emptyList(), viewModel.state.value.artworkPicker?.options)
        assertEquals(emptyList(), sources.connector.artworkChanges)
        viewModel.clear()
    }

    @Test
    fun theImageInUseIsSelectedUntilAnotherIsPicked() = runViewModelTest {
        val viewModel = artworkPicker(movie.copy(posterUrl = "current", thumbUrl = "wide"))
        assertEquals("current" to null, viewModel.state.value.artworkPicker!!.let { it.currentUrl to it.selected })

        viewModel.onAction(ItemMenuAction.SelectArtwork(poster))
        assertTrue(viewModel.state.value.artworkPicker!!.canApply)
        viewModel.onAction(ItemMenuAction.SelectArtwork(null))
        assertTrue(!viewModel.state.value.artworkPicker!!.canApply)

        viewModel.onAction(ItemMenuAction.SelectArtworkKind(ArtworkKind.Landscape))
        assertEquals("wide", viewModel.state.value.artworkPicker!!.currentUrl)
        viewModel.clear()
    }

    @Test
    fun aFailedChangeKeepsThePickerAndThePick() = runViewModelTest {
        val viewModel = artworkPicker()
        viewModel.onAction(ItemMenuAction.SelectArtwork(poster))
        sources.connector.failure = AppError.Unreachable

        viewModel.onAction(ItemMenuAction.ApplyArtwork)
        testScheduler.runCurrent()

        val picker = viewModel.state.value.artworkPicker!!
        assertEquals(poster, picker.selected)
        assertEquals(AppError.Unreachable.userMessage, picker.error)
        assertTrue(!picker.isSaving)
        viewModel.clear()
    }

    private val poster = ArtworkOption("poster", "poster-small", "TMDB")
    private val logo = ArtworkOption("logo", "logo-small", "TMDB")

    private fun TestScope.artworkPicker(item: MediaItem = movie): ItemMenuViewModel {
        sources.connector.artworkEditors += session.sourceId
        sources.connector.artworkOptions = mapOf(ArtworkKind.Poster to listOf(poster), ArtworkKind.Logo to listOf(logo))
        return itemMenu().also {
            it.onAction(ItemMenuAction.Select(ItemMenu(item), ItemMenuEntry.ChangeArtwork))
            testScheduler.runCurrent()
        }
    }

    private fun TestScope.itemMenu() = DefaultLibraryRepository(sources.access, sources.sessionStore).let { ItemMenuViewModel(it, layout, Unified(it).finder) }.also { testScheduler.runCurrent() }

    @Test
    fun titlesThatCantBeFavoritesDontOfferIt() {
        assertEquals(emptyList(), ItemMenu(movie.copy(canBeFavorite = false)).entries.filter { it == ItemMenuEntry.AddToFavorites || it == ItemMenuEntry.RemoveFromFavorites })
    }

    @Test
    fun artworkShowsItsResolutionOnlyWhenKnown() {
        assertEquals("2000 × 3000", poster.copy(width = 2000, height = 3000).resolution)
        assertNull(poster.resolution)
        assertNull(poster.copy(width = 0, height = 0).resolution)
    }
}
