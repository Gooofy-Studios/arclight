package studio.gooofy.arclight.features.trakt

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.player.TitleRatings
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.features.trakt.data.TraktApp
import studio.gooofy.arclight.features.trakt.data.TraktRatings
import studio.gooofy.arclight.features.trakt.data.TraktRatingsStore
import studio.gooofy.arclight.features.trakt.domain.RatedTitle
import studio.gooofy.arclight.features.trakt.domain.TraktError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class TraktRatingsTest {
    private val rated = TitleRatings(8.2, 93, 91)
    private val api = FakeTraktApi().apply { ratings[RatedTitle.Movie("tt1")] = rated }
    private val preferences = InMemoryPreferenceStore()
    private val isOn = MutableStateFlow(true)
    private var now = Instant.fromEpochSeconds(1_000_000)
    private val movie = title(MediaItemType.Movie)

    @Test
    fun aTitleIsAskedForOnce() = runTest {
        val ratings = ratings()

        assertEquals(rated, ratings.of(movie))
        assertEquals(rated, ratings.of(movie))
        assertEquals(listOf<RatedTitle>(RatedTitle.Movie("tt1")), api.ratingRequests)
    }

    @Test
    fun ratingsAreKeptAfterARestart() = runTest {
        ratings().of(movie)
        now += 23.hours

        assertEquals(rated, ratings().of(movie))
        assertEquals(1, api.ratingRequests.size)
    }

    @Test
    fun oldRatingsShowUntilNewOnesArrive() = runTest {
        ratings().of(movie)
        now += 2.days
        val updated = TitleRatings(8.4, 94, 90)
        api.ratings[RatedTitle.Movie("tt1")] = updated

        assertEquals(listOf(rated, updated), ratings().ratings(movie, null).take(2).toList())
    }

    @Test
    fun oldRatingsStayWhenTraktCannotBeReached() = runTest {
        ratings().of(movie)
        now += 2.days
        api.failure = TraktError.Offline
        val seen = mutableListOf<TitleRatings>()

        val watching = launch { ratings().ratings(movie, null).toList(seen) }
        testScheduler.runCurrent()
        watching.cancel()

        assertEquals(listOf(rated), seen)
    }

    @Test
    fun theOldestRatingsAreDroppedWhenFull() {
        val store = TraktRatingsStore(preferences)
        repeat(TraktRatingsStore.MAX_TITLES + 1) { store.save(RatedTitle.Movie("tt$it"), rated, now) }

        val restored = TraktRatingsStore(preferences)

        assertNull(restored[RatedTitle.Movie("tt0")])
        assertNotNull(restored[RatedTitle.Movie("tt1")])
    }

    @Test
    fun nothingIsSentWhileSwitchedOff() = runTest {
        isOn.value = false

        assertEquals(TitleRatings(), ratings().of(movie))
        assertEquals(emptyList(), api.ratingRequests)
    }

    @Test
    fun switchingOffClearsShownRatings() = runTest {
        val seen = mutableListOf<TitleRatings>()
        val watching = launch { ratings().ratings(movie, null).take(3).toList(seen) }
        testScheduler.runCurrent()

        isOn.value = false
        watching.join()

        assertEquals(listOf(TitleRatings(isLoading = true), rated, TitleRatings()), seen)
    }

    @Test
    fun aFailedRequestIsTriedAgainNextTime() = runTest {
        val ratings = ratings()
        api.failure = TraktError.Offline
        assertEquals(TitleRatings(), ratings.of(movie))

        api.failure = null

        assertEquals(rated, ratings.of(movie))
    }

    @Test
    fun anEpisodeIsLookedUpThroughItsShow() = runTest {
        val episode = testItem("e14", type = MediaItemType.Episode, seasonNumber = 5, episodeNumber = 14)
        api.ratings[RatedTitle.Episode("tt1", 5, 14)] = TitleRatings(9.9)

        assertEquals(TitleRatings(), ratings().of(episode))
        assertEquals(TitleRatings(9.9), ratings().of(episode, title(MediaItemType.Series)))
    }

    @Test
    fun anEpisodeWaitsForItsShow() = runTest {
        val episode = testItem("e14", type = MediaItemType.Episode, details = MediaDetails(seriesId = ItemId("show")))

        assertEquals(TitleRatings(isLoading = true), ratings().ratings(episode, null).first())
    }

    @Test
    fun titlesWithoutAnImdbIdAreNotLookedUp() = runTest {
        assertEquals(TitleRatings(), ratings().of(testItem(type = MediaItemType.Movie, providerIds = mapOf("tmdb" to "1"))))
        assertEquals(TitleRatings(), ratings().of(title(MediaItemType.Collection)))
        assertEquals(TitleRatings(), ratings(clientId = "").of(movie))
        assertEquals(emptyList(), api.ratingRequests)
    }

    private fun ratings(clientId: String = "client") =
        TraktRatings(api, TraktApp(clientId, "Arclight/1"), TraktRatingsStore(preferences), isOn) { now }

    private suspend fun TraktRatings.of(item: MediaItem, series: MediaItem? = null) = ratings(item, series).first { !it.isLoading }

    private fun title(type: MediaItemType): MediaItem = testItem(type = type, providerIds = mapOf("imdb" to "tt1"))
}
