package studio.gooofy.arclight.features.library

import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UnifiedTitlesTest {
    private val home = testSession("home", "Home")
    private val office = testSession("office", "Office")
    private val sources = TestSources(home, office)
    private val unified = Unified(DefaultLibraryRepository(sources.access, sources.sessionStore))

    @Test
    fun sameMovieOnTwoServersBecomesOneItem() = runTest {
        val merged = unified.titles.merge(listOf(movie("a", home.sourceId), movie("b", office.sourceId)))

        assertEquals(listOf("a"), merged.ids)
        assertEquals(listOf("b"), merged.single().copies.ids)
    }

    @Test
    fun anySharedProviderIdIsAMatch() = runTest {
        val first = movie("a", home.sourceId, mapOf("imdb" to "tt1", "tmdb" to "10"))
        val second = movie("b", office.sourceId, mapOf("imdb" to "tt9", "tmdb" to "10"))

        assertEquals(listOf("a"), unified.titles.merge(listOf(first, second)).ids)
    }

    @Test
    fun titlesWithoutProviderIdsAreNeverMatchedByName() = runTest {
        val first = testItem("a", sourceId = home.sourceId, title = "Dune")
        val second = testItem("b", sourceId = office.sourceId, title = "Dune")

        assertEquals(listOf("a", "b"), unified.titles.merge(listOf(first, second)).ids)
    }

    @Test
    fun movieAndShowWithTheSameIdStaySeparate() = runTest {
        val show = movie("b", office.sourceId).copy(type = MediaItemType.Series)

        assertEquals(listOf("a", "b"), unified.titles.merge(listOf(movie("a", home.sourceId), show)).ids)
    }

    @Test
    fun copiesOnTheSameServerStaySeparate() = runTest {
        assertEquals(listOf("a", "b"), unified.titles.merge(listOf(movie("a", home.sourceId), movie("b", home.sourceId))).ids)
    }

    @Test
    fun mergedTitleIsWatchedIfAnyCopyIsAndResumesFromTheFurthestCopy() = runTest {
        val first = movie("a", home.sourceId).copy(userData = testItem(positionSeconds = 120.0).userData)
        val second = movie("b", office.sourceId).copy(userData = testItem(positionSeconds = 900.0, played = true).userData)
        val third = movie("c", SourceId("garage"))

        val title = unified.titles.merge(listOf(first, second, third)).single()

        assertTrue(title.userData.played)
        assertEquals(900.0, title.userData.positionSeconds)
        assertEquals(listOf("b", "c"), title.copies.ids)
    }

    @Test
    fun episodesMatchBySeriesAndEpisodeNumber() = runTest {
        sources.connector.items[ItemId("show-a")] = show("show-a", home.sourceId)
        sources.connector.items[ItemId("show-b")] = show("show-b", office.sourceId)

        val merged = unified.titles.merge(
            listOf(episode("a2", home.sourceId, "show-a", 2), episode("b2", office.sourceId, "show-b", 2), episode("b3", office.sourceId, "show-b", 3)),
        )

        assertEquals(listOf("a2", "b3"), merged.ids)
        assertEquals(listOf("b2"), merged.first().copies.ids)
    }

    @Test
    fun continueWatchingKeepsOneEpisodePerShowAcrossServers() = runTest {
        sources.connector.items[ItemId("show-a")] = show("show-a", home.sourceId)
        sources.connector.items[ItemId("show-b")] = show("show-b", office.sourceId)

        val row = unified.titles.merge(listOf(episode("a5", home.sourceId, "show-a", 5), episode("b3", office.sourceId, "show-b", 3)), onePerShow = true)

        assertEquals(listOf("a5"), row.ids)
    }

    @Test
    fun nothingMergesWhenTheSwitchIsOff() = runTest {
        unified.settings.setMergesTitles(false)

        assertEquals(listOf("a", "b"), unified.titles.merge(listOf(movie("a", home.sourceId), movie("b", office.sourceId))).ids)
        assertFalse(unified.titles.mergesTitles)
    }
}

internal val List<MediaItem>.ids: List<String> get() = map { it.id.value }

internal fun movie(id: String, sourceId: SourceId, providerIds: Map<String, String> = mapOf("imdb" to "tt1")) =
    testItem(id, sourceId = sourceId, title = "Dune", providerIds = providerIds)

internal fun show(id: String, sourceId: SourceId) =
    testItem(id, sourceId = sourceId, type = MediaItemType.Series, title = "Severance", providerIds = mapOf("tvdb" to "371980"))

internal fun episode(id: String, sourceId: SourceId, seriesId: String, number: Int, season: Int = 1) = testItem(
    id,
    sourceId = sourceId,
    type = MediaItemType.Episode,
    details = MediaDetails(seriesId = ItemId(seriesId)),
    seasonNumber = season,
    episodeNumber = number,
)
