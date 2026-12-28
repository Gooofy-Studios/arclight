package studio.gooofy.arclight.features.library

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ExtraKind
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.UserData
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.LibraryChanges
import studio.gooofy.arclight.core.player.OnlineRatings
import studio.gooofy.arclight.core.player.TitleRatings
import studio.gooofy.arclight.core.player.TrackChoiceProvider
import studio.gooofy.arclight.core.player.TrackChoices
import studio.gooofy.arclight.core.player.TrackSelection
import studio.gooofy.arclight.core.player.VersionOption
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.appleCapabilities
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.presentation.DetailAction
import studio.gooofy.arclight.features.library.presentation.DetailState
import studio.gooofy.arclight.features.library.presentation.DetailViewModel
import studio.gooofy.arclight.features.library.presentation.PlayLabel
import studio.gooofy.arclight.features.library.presentation.audienceScoreLabel
import studio.gooofy.arclight.features.library.presentation.criticScoreLabel
import studio.gooofy.arclight.features.library.presentation.imdbRatingLabel
import studio.gooofy.arclight.features.library.presentation.isAudienceFresh
import studio.gooofy.arclight.features.library.presentation.isCriticFresh
import studio.gooofy.arclight.features.library.presentation.isWatched
import studio.gooofy.arclight.features.library.presentation.playLabel
import studio.gooofy.arclight.features.library.presentation.serverRatingLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DetailViewModelTest {
    private val session = testSession()
    private val sources = TestSources(session)

    @Test
    fun movieOffersResumeWithTheDefaultTracks() = runViewModelTest {
        sources.connector.item = testItem(positionSeconds = 600.0, runtimeSeconds = 3600.0)

        val state = detailViewModel().state.value

        assertEquals(PlayLabel("Resume", "50 min left"), state.playLabel)
        assertEquals(TrackSelection(VersionId("version"), 1, null), state.start().selection)
        assertTrue(state.canRestart)
    }

    @Test
    fun playingATitleTurnsPlayIntoResume() = runViewModelTest {
        val changes = LibraryChanges()
        val viewModel = detailViewModel(changes = changes)
        assertEquals("Play", viewModel.state.value.playLabel?.title)

        sources.connector.item = testItem(positionSeconds = 600.0, runtimeSeconds = 3600.0)
        changes.changed(ItemId("item"))
        testScheduler.advanceUntilIdle()

        assertEquals(PlayLabel("Resume", "50 min left"), viewModel.state.value.playLabel)
    }

    @Test
    fun seriesPlaysTheNextEpisodeAndOpensItsSeason() = runViewModelTest {
        val seasons = listOf(season("s1"), season("s2"))
        val next = episode("e5", seasonId = "s2")
        sources.connector.item = testItem("show", type = MediaItemType.Series)
        sources.connector.children = seasons
        sources.connector.seriesNextUp[ItemId("show")] = listOf(next)
        sources.connector.seasonEpisodes[ItemId("s2")] = listOf(next)

        val state = detailViewModel("show").state.value

        assertEquals(ItemId("s2"), state.seasonId)
        assertEquals(listOf(next), state.episodes)
        assertEquals(next, state.playTarget)
        assertEquals(PlayLabel("Play S2 E5", null), state.playLabel)
        assertFalse(state.canRestart)
    }

    @Test
    fun aSlowServerDoesNotHoldUpSeasonsAndItsProgressIsAddedLater() = runViewModelTest {
        val office = testSession("office", "Office")
        val sources = TestSources(session, office)
        val ids = mapOf("imdb" to "tt1")
        val answer = Job()
        sources.connector.item = testItem("show", type = MediaItemType.Series).copy(sourceId = session.sourceId, providerIds = ids)
        sources.connector.children = listOf(season("s1"), season("s2").copy(episodeNumber = 2))
        sources.connector.seasonEpisodes[ItemId("s1")] = listOf(episode("e1", "s1", season = 1, number = 1))
        sources.connector.seasonEpisodes[ItemId("s2")] = listOf(episode("e5", "s2", season = 2, number = 5))
        sources.connector.seriesNextUp[ItemId("show")] = listOf(episode("e1", "s1", season = 1, number = 1))
        sources.connector.catalog[office.sourceId] = listOf(testItem("copy", type = MediaItemType.Series).copy(sourceId = office.sourceId, providerIds = ids))
        sources.connector.seriesEpisodes[ItemId("copy")] = emptyList()
        sources.connector.seriesNextUp[ItemId("copy")] = listOf(episode("x5", "x2", season = 2, number = 5).copy(sourceId = office.sourceId))
        sources.connector.answersAfter[office.sourceId] = answer
        val viewModel = detailViewModel("show", sources = sources)

        assertEquals(listOf("e1"), viewModel.state.value.episodes.map { it.id.value })

        answer.complete()
        testScheduler.advanceUntilIdle()

        assertEquals("e5", viewModel.state.value.playTarget?.id?.value)
    }

    @Test
    fun aFailedSeriesLoadSaysSoInsteadOfHidingTheEpisodes() = runViewModelTest {
        val changes = LibraryChanges()
        val viewModel = detailViewModel("show", changes = changes, sources = sources.apply {
            connector.item = testItem("show", type = MediaItemType.Series)
            connector.seasonsFailure = AppError.Unreachable
        })
        testScheduler.advanceUntilIdle()
        assertEquals(AppError.Unreachable, viewModel.state.value.episodesError)

        sources.connector.seasonsFailure = null
        sources.connector.children = listOf(season("s1"))
        sources.connector.seasonEpisodes[ItemId("s1")] = listOf(episode("e1", seasonId = "s1"))
        viewModel.onAction(DetailAction.Refresh)
        testScheduler.advanceUntilIdle()

        assertEquals(null, viewModel.state.value.episodesError)
        assertEquals(1, viewModel.state.value.episodes.size)
    }

    @Test
    fun unstartedSeriesKeepsPlayingTheFirstEpisodeAcrossSeasons() = runViewModelTest {
        val first = episode("e1", seasonId = "s1")
        sources.connector.item = testItem("show", type = MediaItemType.Series)
        sources.connector.children = listOf(season("s1"), season("s2"))
        sources.connector.seasonEpisodes[ItemId("s1")] = listOf(first)
        sources.connector.seasonEpisodes[ItemId("s2")] = listOf(episode("e9", seasonId = "s2"))
        val viewModel = detailViewModel("show")

        viewModel.onAction(DetailAction.SelectSeason(ItemId("s2")))
        testScheduler.advanceUntilIdle()

        assertEquals(first, viewModel.state.value.playTarget)
    }

    @Test
    fun startedEpisodeOfASeriesCanBeRestarted() = runViewModelTest {
        val next = episode("e5", seasonId = "s2").copy(userData = UserData(played = false, positionSeconds = 300.0))
        sources.connector.item = testItem("show", type = MediaItemType.Series)
        sources.connector.children = listOf(season("s2"))
        sources.connector.seriesNextUp[ItemId("show")] = listOf(next)
        sources.connector.seasonEpisodes[ItemId("s2")] = listOf(next)

        assertTrue(detailViewModel("show").state.value.canRestart)
    }

    @Test
    fun movieOffersSimilarTitlesAndItsCollectionsInMore() = runViewModelTest {
        val collection = testItem("saga", type = MediaItemType.Collection, title = "Saga")
        val similar = testItem("other")
        sources.connector.item = testItem()
        sources.connector.collections[ItemId("item")] = listOf(collection)
        sources.connector.similar[ItemId("item")] = listOf(similar)

        val state = detailViewModel().state.value

        assertEquals(listOf(similar), state.similar)
        assertEquals(listOf("Add to collection", "Go to Saga"), state.moreEntries.map { it.label })
    }

    @Test
    fun administratorsCanChangeArtworkFromMore() = runViewModelTest {
        sources.connector.item = testItem()
        sources.connector.artworkEditors += session.sourceId

        assertEquals(listOf("Add to collection", "Change artwork"), detailViewModel().state.value.moreEntries.map { it.label })
    }

    @Test
    fun similarTitlesStayTheSameWhenComingBack() = runViewModelTest {
        val shown = testItem("other")
        sources.connector.item = testItem()
        sources.connector.similar[ItemId("item")] = listOf(shown)
        val viewModel = detailViewModel()

        sources.connector.similar[ItemId("item")] = listOf(testItem("another"))
        viewModel.onAction(DetailAction.Refresh)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(shown), viewModel.state.value.similar)
    }

    @Test
    fun rewatchingAWatchedTitleOffersResume() = runViewModelTest {
        sources.connector.item = testItem(played = true, positionSeconds = 600.0, runtimeSeconds = 3600.0)

        val state = detailViewModel().state.value

        assertEquals(PlayLabel("Resume", "50 min left"), state.playLabel)
        assertFalse(state.item!!.isWatched)
    }

    @Test
    fun switchingToAPrefetchedSeasonIsInstant() = runViewModelTest {
        val later = episode("e9", seasonId = "s2")
        sources.connector.item = testItem("show", type = MediaItemType.Series)
        sources.connector.children = listOf(season("s1"), season("s2"))
        sources.connector.seasonEpisodes[ItemId("s1")] = listOf(episode("e1", seasonId = "s1"))
        sources.connector.seasonEpisodes[ItemId("s2")] = listOf(later)
        val viewModel = detailViewModel("show")
        sources.connector.seasonEpisodes.clear()

        viewModel.onAction(DetailAction.SelectSeason(ItemId("s2")))

        assertEquals(listOf(later), viewModel.state.value.episodes)
    }

    @Test
    fun keepsTheChosenTracksAcrossRefresh() = runViewModelTest {
        sources.connector.item = testItem()
        val viewModel = detailViewModel()

        viewModel.onAction(DetailAction.SelectSubtitle(3))
        viewModel.onAction(DetailAction.Refresh)
        testScheduler.advanceUntilIdle()

        assertEquals(3, viewModel.state.value.start().selection?.subtitleStreamIndex)
    }

    @Test
    fun moviesShowTheirTrailerExtrasAndCollection() = runViewModelTest {
        val trailer = extra("trailer", ExtraKind.Trailer)
        val featurette = extra("featurette", ExtraKind.Featurette)
        sources.connector.item = testItem("movie")
        sources.connector.extras[ItemId("movie")] = listOf(trailer, featurette)
        sources.connector.collections[ItemId("movie")] = listOf(testItem("saga", type = MediaItemType.Collection).copy(title = "The Saga"))

        val state = detailViewModel("movie").state.value

        assertEquals(trailer, state.trailer)
        assertEquals(listOf(featurette), state.extrasRow)
        assertEquals("Go to The Saga", state.moreEntries.last().label)
        assertTrue(state.extraStart.isExtra)
    }

    @Test
    fun unnumberedSeasonItemsBecomeSeasonExtras() = runViewModelTest {
        val first = episode("e1", seasonId = "s1")
        val bloopers = episode("bloopers", seasonId = "s1").copy(episodeNumber = null)
        sources.connector.item = testItem("show", type = MediaItemType.Series)
        sources.connector.children = listOf(season("s1"))
        sources.connector.seasonEpisodes[ItemId("s1")] = listOf(first, bloopers)

        val state = detailViewModel("show").state.value

        assertEquals(listOf(first), state.episodes)
        assertEquals(listOf(bloopers), state.seasonExtras)
        assertEquals(first, state.playTarget)
    }

    @Test
    fun seasonsWithoutEpisodeNumbersKeepEveryItemAsAnEpisode() = runViewModelTest {
        val items = listOf("a", "b").map { episode(it, seasonId = "s1").copy(episodeNumber = null) }
        sources.connector.item = testItem("show", type = MediaItemType.Series)
        sources.connector.children = listOf(season("s1"))
        sources.connector.seasonEpisodes[ItemId("s1")] = items

        val state = detailViewModel("show").state.value

        assertEquals(items, state.episodes)
        assertTrue(state.seasonExtras.isEmpty())
    }

    private fun extra(id: String, kind: ExtraKind) =
        testItem(id, type = MediaItemType.Video).let { it.copy(details = it.details.copy(extraKind = kind)) }

    @Test
    fun aTitleFromASignedOutUserShowsAnError() = runViewModelTest {
        sources.sessionStore.remove(session.sourceId)

        assertEquals(AppError.SignedOut, detailViewModel().state.value.error)
    }

    @Test
    fun onlineRatingsReplaceTheServersOwn() = runViewModelTest {
        val online = MutableStateFlow(TitleRatings(8.2, 93, 59))
        sources.connector.item = testItem(details = MediaDetails(communityRating = 7.9, criticRating = 40))
        val viewModel = detailViewModel(ratings = FixedRatings(online))

        with(viewModel.state.value) {
            assertEquals(listOf("8.2", null, "93%", "59%"), ratingLabels)
            assertTrue(isCriticFresh)
            assertFalse(isAudienceFresh)
        }

        online.value = TitleRatings()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(null, "7.9", "40%", null), viewModel.state.value.ratingLabels)
        assertFalse(viewModel.state.value.isCriticFresh)
    }

    @Test
    fun imdbHoldsItsPlaceWhileRatingsLoad() = runViewModelTest {
        val online = MutableStateFlow(TitleRatings(isLoading = true))
        sources.connector.item = testItem(details = MediaDetails(communityRating = 7.9, criticRating = 40))
        val viewModel = detailViewModel(ratings = FixedRatings(online))

        assertEquals(listOf("0.0", null, "40%", null), viewModel.state.value.ratingLabels)

        online.value = TitleRatings()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(null, "7.9", "40%", null), viewModel.state.value.ratingLabels)
    }

    private val DetailState.ratingLabels get() = listOf(imdbRatingLabel, serverRatingLabel, criticScoreLabel, audienceScoreLabel)

    private class FixedRatings(private val ratings: Flow<TitleRatings>) : OnlineRatings {
        override fun ratings(item: MediaItem, series: MediaItem?): Flow<TitleRatings> = ratings
    }

    private fun TestScope.detailViewModel(id: String = "item", ratings: OnlineRatings = OnlineRatings.None, changes: LibraryChanges = LibraryChanges(), sources: TestSources = this@DetailViewModelTest.sources): DetailViewModel =
        DefaultLibraryRepository(sources.access, sources.sessionStore, changes).let { DetailViewModel(session.sourceId, ItemId(id), appleCapabilities, it, FirstVersionChoices(), Unified(it).finder, ratings) }
            .also { testScheduler.advanceUntilIdle() }

    private fun season(id: String) = testItem(id, type = MediaItemType.Season, versions = emptyList())

    private fun episode(id: String, seasonId: String, season: Int = 2, number: Int = 5) = testItem(
        id,
        type = MediaItemType.Episode,
        details = MediaDetails(seasonId = ItemId(seasonId)),
    ).copy(seasonNumber = season, episodeNumber = number)

    internal class FirstVersionChoices : TrackChoiceProvider {
        var subtitle: Int? = null

        override fun choices(item: MediaItem, capabilities: DeviceCapabilities, version: VersionOption?): TrackChoices? {
            val chosen = item.versions.firstOrNull { it.id == version?.id } ?: item.versions.firstOrNull() ?: return null
            return TrackChoices(
                versions = item.versions.map { VersionOption(it.id, it.container, item.sourceId, item.id) },
                audioTracks = emptyList(),
                subtitles = emptyList(),
                selection = TrackSelection(chosen.id, chosen.audio.firstOrNull()?.index, subtitle),
            )
        }

        override fun remember(item: MediaItem, version: VersionOption?) = Unit

        override fun rememberSubtitle(item: MediaItem, version: VersionOption, streamIndex: Int?) {
            subtitle = streamIndex
        }
    }
}
