package studio.gooofy.arclight.features.library

import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.model.ExtraKind
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.DeviceCapabilities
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
import studio.gooofy.arclight.features.library.presentation.DetailViewModel
import studio.gooofy.arclight.features.library.presentation.PlayLabel
import studio.gooofy.arclight.features.library.presentation.collectionLabel
import studio.gooofy.arclight.features.library.presentation.playLabel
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
    fun toggleWatchedMarksTheItemAndReloads() = runViewModelTest {
        sources.connector.item = testItem(positionSeconds = 600.0, runtimeSeconds = 3600.0)
        val viewModel = detailViewModel()

        viewModel.onAction(DetailAction.ToggleWatched)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(ItemId("item") to true), sources.connector.playedChanges)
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
        assertEquals("Part of The Saga", state.collectionLabel)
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

    private fun TestScope.detailViewModel(id: String = "item"): DetailViewModel =
        DetailViewModel(session.sourceId, ItemId(id), appleCapabilities, DefaultLibraryRepository(sources.access, sources.sessionStore), FirstVersionChoices)
            .also { testScheduler.advanceUntilIdle() }

    private fun season(id: String) = testItem(id, type = MediaItemType.Season, versions = emptyList())

    private fun episode(id: String, seasonId: String) = testItem(
        id,
        type = MediaItemType.Episode,
        details = MediaDetails(seasonId = ItemId(seasonId)),
    ).copy(seasonNumber = 2, episodeNumber = 5)

    private object FirstVersionChoices : TrackChoiceProvider {
        override fun choices(item: MediaItem, capabilities: DeviceCapabilities, versionId: VersionId?): TrackChoices? {
            val version = item.versions.firstOrNull { it.id == versionId } ?: item.versions.firstOrNull() ?: return null
            return TrackChoices(
                versions = item.versions.map { VersionOption(it.id, it.container) },
                audioTracks = emptyList(),
                subtitles = emptyList(),
                selection = TrackSelection(version.id, version.audio.firstOrNull()?.index, null),
            )
        }
    }
}
