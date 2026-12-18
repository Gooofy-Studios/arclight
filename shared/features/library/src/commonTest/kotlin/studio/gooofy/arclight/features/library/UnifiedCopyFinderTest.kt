package studio.gooofy.arclight.features.library

import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.withCopies
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UnifiedCopyFinderTest {
    private val home = testSession("home", "Home")
    private val office = testSession("office", "Office")
    private val sources = TestSources(home, office)
    private val unified = Unified(DefaultLibraryRepository(sources.access, sources.sessionStore))

    @Test
    fun findsTheSameMovieOnTheOtherServers() = runTest {
        sources.connector.catalog[office.sourceId] = listOf(movie("b", office.sourceId), movie("other", office.sourceId, mapOf("imdb" to "tt2")))

        assertEquals(listOf("b"), unified.finder.copiesOf(movie("a", home.sourceId)).ids)
        assertEquals(listOf(office.sourceId), sources.connector.providerLookups)
    }

    @Test
    fun aFoundMovieBringsEveryVersionFromItsDetails() = runTest {
        sources.connector.catalog[office.sourceId] = listOf(movie("b", office.sourceId))
        sources.connector.items[ItemId("b")] = movie("b", office.sourceId).copy(versions = listOf(testVersion("standard"), testVersion("hdr")))

        val copy = unified.finder.copiesOf(movie("a", home.sourceId)).single()

        assertEquals(listOf("standard", "hdr"), copy.versions.map { it.id.value })
    }

    @Test
    fun findsTheSameEpisodeThroughItsShow() = runTest {
        sources.connector.items[ItemId("show-a")] = show("show-a", home.sourceId)
        sources.connector.catalog[office.sourceId] = listOf(show("show-b", office.sourceId))
        sources.connector.seriesEpisodes[ItemId("show-b")] = listOf(episode("b1", office.sourceId, "show-b", 1), episode("b2", office.sourceId, "show-b", 2))

        assertEquals(listOf("b2"), unified.finder.copiesOf(episode("a2", home.sourceId, "show-a", 2)).ids)
    }

    @Test
    fun reusesCopiesAlreadyFoundInALibraryList() = runTest {
        val merged = movie("a", home.sourceId).withCopies(listOf(movie("b", office.sourceId)))

        assertEquals(listOf("b"), unified.finder.copiesOf(merged).ids)
        assertTrue(sources.connector.providerLookups.isEmpty())
    }

    @Test
    fun looksNothingUpWhenMergingIsOff() = runTest {
        unified.settings.setMergesTitles(false)
        sources.connector.catalog[office.sourceId] = listOf(movie("b", office.sourceId))

        assertTrue(unified.finder.copiesOf(movie("a", home.sourceId)).isEmpty())
        assertTrue(sources.connector.providerLookups.isEmpty())
    }

    @Test
    fun picksTheBestVersionOnlyWhileMerging() {
        assertTrue(unified.finder.picksBestVersion)

        unified.settings.setMergesTitles(false)

        assertEquals(false, unified.finder.picksBestVersion)
    }
}
