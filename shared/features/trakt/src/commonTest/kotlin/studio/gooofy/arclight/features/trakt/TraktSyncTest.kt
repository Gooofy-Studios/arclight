package studio.gooofy.arclight.features.trakt

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Profile
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.features.trakt.data.DefaultTraktEngine
import studio.gooofy.arclight.features.trakt.data.TraktStateStore
import studio.gooofy.arclight.features.trakt.domain.TraktError
import studio.gooofy.arclight.features.trakt.domain.TraktOptions
import studio.gooofy.arclight.features.trakt.domain.TraktStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class TraktSyncTest {
    private val trakt = TraktHarness()
    private val server = SourceId("server")

    private fun TestScope.engine(pro: ProAccess = ProAccess.Unlocked, harness: TraktHarness = trakt) = with(harness) {
        DefaultTraktEngine(pro, accounts, states, sync, sources.sessionStore, lists, backgroundScope) { clock }.also { it.start() }
    }

    private fun TestScope.settle() {
        runCurrent()
        advanceTimeBy(1.seconds)
        runCurrent()
    }

    private fun titles(vararg items: MediaItem) {
        trakt.connector.titles[server] = items.toList()
    }

    private val marked: List<String> get() = trakt.connector.playedChanges.filter { it.second }.map { it.first.value }

    @Test
    fun connectingMarksWhatEitherSideIsMissing() = runTest {
        titles(trakt.movie("both", "2026-01-01T20:00:00Z"), trakt.movie("here", "2026-02-02T20:00:00Z"), trakt.movie("there"), trakt.movie("neither"))
        trakt.api.watch(MediaItemType.Movie, mapOf("imdb" to "tt-both"), "2025-05-05T20:00:00Z")
        trakt.api.watch(MediaItemType.Movie, mapOf("imdb" to "tt-there"), "2025-06-06T20:00:00Z")
        trakt.connect()

        val outcome = trakt.pass()

        assertEquals(listOf("there"), marked)
        assertEquals(Instant.parse("2025-06-06T20:00:00Z"), trakt.connector.playedDates[ItemId("there")])
        assertEquals(listOf(Instant.parse("2026-02-02T20:00:00Z")), trakt.api.sent.map { it.at })
        assertEquals(1, outcome.imported)
        assertTrue(trakt.connector.playedChanges.all { it.second })
    }

    @Test
    fun connectingMatchesEpisodesByShowAndNumber() = runTest {
        titles(trakt.show("lost"))
        trakt.connector.seriesEpisodes[ItemId("lost")] =
            listOf(trakt.episode("lost", 1, 1), trakt.episode("lost", 1, 2, "2026-03-03T20:00:00Z"), trakt.episode("lost", 2, 1))
        trakt.api.watch(MediaItemType.Series, mapOf("tvdb" to "tv-lost"), "2025-01-01T20:00:00Z", season = 1, episode = 1)
        trakt.connect()

        trakt.pass()

        assertEquals(listOf("lost-s1e1"), marked)
        assertEquals(listOf(1 to 2), trakt.api.sent.map { it.season to it.episode })
    }

    @Test
    fun aSecondPassChangesNothing() = runTest {
        titles(trakt.movie("here", "2026-02-02T20:00:00Z"), trakt.movie("there"))
        trakt.api.watch(MediaItemType.Movie, mapOf("imdb" to "tt-there"), "2025-06-06T20:00:00Z")
        trakt.connect()
        trakt.pass()

        trakt.pass()
        trakt.pass()

        assertEquals(1, marked.size)
        assertEquals(1, trakt.api.sent.size)
    }

    @Test
    fun aServerThatCantBeReachedMergesLater() = runTest {
        titles(trakt.movie("there"))
        trakt.api.watch(MediaItemType.Movie, mapOf("imdb" to "tt-there"), "2025-06-06T20:00:00Z")
        trakt.connector.failingSources[server] = AppError.Unreachable
        trakt.connect()

        assertEquals(false, trakt.pass().isComplete)
        assertEquals(emptyList(), marked)
        trakt.connector.failingSources.clear()

        assertEquals(true, trakt.pass().isComplete)
        assertEquals(listOf("there"), marked)
    }

    @Test
    fun aLaterWatchOnTraktArrivesHere() = runTest {
        titles(trakt.movie("film"))
        trakt.connect()
        trakt.pass()

        trakt.api.watch(MediaItemType.Movie, mapOf("imdb" to "tt-film"), "2026-12-05T20:00:00Z")
        trakt.pass()

        assertEquals(listOf("film"), marked)
    }

    @Test
    fun aDeviceThatReceivesTheConnectionOnlyTakesLaterWatches() = runTest {
        titles(trakt.movie("old"), trakt.movie("new"))
        trakt.api.watch(MediaItemType.Movie, mapOf("imdb" to "tt-old"), "2025-06-06T20:00:00Z")
        trakt.api.watch(MediaItemType.Movie, mapOf("imdb" to "tt-new"), "2026-12-02T20:00:00Z")
        trakt.connect()
        trakt.accounts.markMerged("main", "server")

        trakt.pass()

        assertEquals(listOf("new"), marked)
    }

    @Test
    fun unwatchingHereBeatsAnOlderTraktPlayButNotANewerOne() = runTest {
        val film = trakt.movie("film")
        titles(film)
        trakt.connect()
        val engine = engine()
        settle()

        trakt.clock = CONNECTED_AT + 2.days
        engine.marked(listOf(film), played = false)
        settle()
        trakt.api.watch(MediaItemType.Movie, mapOf("imdb" to "tt-film"), "2026-12-02T20:00:00Z")
        engine.resume()
        settle()
        assertEquals(emptyList(), marked)

        trakt.api.watch(MediaItemType.Movie, mapOf("imdb" to "tt-film"), "2026-12-04T20:00:00Z")
        engine.resume()
        settle()
        assertEquals(listOf("film"), marked)
    }

    @Test
    fun unwatchingRemovesOnlyThePlayArclightSent() = runTest {
        val film = trakt.movie("film", "2025-01-01T20:00:00Z")
        titles(film)
        trakt.api.watch(MediaItemType.Movie, mapOf("imdb" to "tt-film"), "2025-01-01T20:00:00Z")
        trakt.connect()
        val engine = engine()
        settle()

        engine.finished(film)
        settle()
        assertEquals(listOf(Instant.parse("2025-01-01T20:00:00Z"), CONNECTED_AT.toWholeMinute()), trakt.api.watchedAt("m1"))
        trakt.clock += 5.minutes
        engine.marked(listOf(film), played = false)
        settle()

        assertEquals(listOf(Instant.parse("2025-01-01T20:00:00Z")), trakt.api.watchedAt("m1"))
    }

    @Test
    fun unwatchingAShowRemovesTheEpisodesArclightSent() = runTest {
        val show = trakt.show("lost")
        titles(show)
        trakt.connector.seriesEpisodes[ItemId("lost")] = listOf(trakt.episode("lost", 1, 1), trakt.episode("lost", 1, 2))
        trakt.api.watch(MediaItemType.Series, mapOf("tvdb" to "tv-lost"), "2025-01-01T20:00:00Z", season = 1, episode = 1)
        trakt.connect()
        trakt.accounts.markMerged("main", "server")
        val engine = engine()
        settle()

        engine.marked(listOf(show), played = true)
        settle()
        assertEquals(listOf(1 to 2), trakt.api.sent.map { it.season to it.episode })
        engine.marked(listOf(show), played = false)
        settle()

        assertEquals(1, trakt.api.watchedAt("e1.1.1").size)
        assertEquals(0, trakt.api.watchedAt("e1.1.2").size)
    }

    @Test
    fun finishingATitleAgainAddsAPlayButMarkingItDoesNot() = runTest {
        val film = trakt.movie("film", "2025-01-01T20:00:00Z")
        titles(film)
        trakt.api.watch(MediaItemType.Movie, mapOf("imdb" to "tt-film"), "2025-01-01T20:00:00Z")
        trakt.connect()
        val engine = engine()
        settle()

        engine.marked(listOf(film), played = true)
        settle()
        assertEquals(0, trakt.api.sent.size)
        engine.finished(film)
        settle()

        assertEquals(1, trakt.api.sent.size)
    }

    @Test
    fun playsFinishedOfflineAreSentLaterWithTheirOwnTime() = runTest {
        val film = trakt.movie("film")
        titles(film)
        trakt.connect()
        trakt.accounts.markMerged("main", "server")
        val engine = engine()
        settle()

        trakt.api.failure = TraktError.Offline
        trakt.clock = CONNECTED_AT + 1.days
        engine.finished(film)
        settle()
        assertEquals(TraktStatus.Offline, engine.status.value)
        assertEquals(1, engine.waiting.value)

        trakt.api.failure = null
        trakt.clock = CONNECTED_AT + 3.days
        engine.resume()
        settle()

        assertEquals(listOf<Instant?>(CONNECTED_AT + 1.days), trakt.api.sent.map { it.at })
        assertEquals(0, engine.waiting.value)
    }

    @Test
    fun theQueueSurvivesARestart() = runTest {
        titles(trakt.movie("film"))
        trakt.connect()
        trakt.accounts.markMerged("main", "server")
        trakt.api.failure = TraktError.Offline
        engine().also { settle() }.finished(trakt.movie("film"))
        settle()

        val restored = TraktStateStore(trakt.preferences)

        assertEquals(1, restored.state("main", "connection").queue.size)
    }

    @Test
    fun watchingAndUnwatchingOfflineSendsNothing() = runTest {
        val film = trakt.movie("film")
        titles(film)
        trakt.connect()
        trakt.accounts.markMerged("main", "server")
        trakt.api.failure = TraktError.Offline
        val engine = engine()
        settle()

        engine.finished(film)
        settle()
        engine.marked(listOf(film), played = false)
        settle()
        trakt.api.failure = null
        engine.resume()
        settle()

        assertEquals(emptyList(), trakt.api.sent)
        assertEquals(0, engine.waiting.value)
    }

    @Test
    fun aPlayWhoseAnswerGotLostIsNotSentTwice() = runTest {
        val film = trakt.movie("film")
        titles(film)
        trakt.connect()
        trakt.accounts.markMerged("main", "server")
        val engine = engine()
        settle()

        trakt.api.losesResponses = true
        engine.finished(film)
        settle()
        trakt.api.losesResponses = false
        engine.resume()
        settle()

        assertEquals(1, trakt.api.sent.size)
        assertEquals(0, engine.waiting.value)
    }

    @Test
    fun aBusyTraktIsLeftAloneForAsLongAsItAsks() = runTest {
        trakt.connect()
        trakt.api.failure = TraktError.Busy(30.seconds)
        val engine = engine()
        settle()
        val asked = trakt.api.activityRequests

        engine.resume()
        advanceTimeBy(20.seconds)
        runCurrent()
        assertEquals(TraktStatus.Busy, engine.status.value)
        assertEquals(asked, trakt.api.activityRequests)
        trakt.api.failure = null
        advanceTimeBy(15.seconds)
        runCurrent()

        assertEquals(TraktStatus.Idle, engine.status.value)
    }

    @Test
    fun nothingIsSentWithoutProOrFromAnotherProfile() = runTest {
        val film = trakt.movie("film")
        titles(film)
        trakt.connect()
        trakt.accounts.markMerged("main", "server")
        engine(ProAccess.Locked).also { settle() }.finished(film)
        settle()
        assertEquals(emptyList(), trakt.api.sent)

        trakt.sources.profiles.save(Profile("kid", "Kid"))
        val engine = engine()
        trakt.sources.activeProfile.select("kid")
        settle()
        engine.finished(film)
        settle()

        assertEquals(emptyList(), trakt.api.sent)
    }

    @Test
    fun turningOffSendingKeepsPlaysHereAndDropsWhatWaits() = runTest {
        val film = trakt.movie("film")
        titles(film)
        trakt.connect()
        trakt.accounts.markMerged("main", "server")
        trakt.api.failure = TraktError.Offline
        val engine = engine()
        settle()
        engine.finished(film)
        settle()
        assertEquals(1, engine.waiting.value)

        trakt.accounts.setOptions("main", TraktOptions(sendsPlays = false))
        trakt.api.failure = null
        engine.resume()
        settle()
        engine.finished(film)
        settle()

        assertEquals(emptyList(), trakt.api.sent)
        assertEquals(0, engine.waiting.value)
    }

    @Test
    fun marksCanStayHereWhileFinishedTitlesAreSent() = runTest {
        val marked = trakt.movie("marked")
        val finished = trakt.movie("finished")
        titles(marked, finished)
        trakt.connect()
        trakt.accounts.markMerged("main", "server")
        trakt.accounts.setOptions("main", TraktOptions(sendsMarked = false))
        val engine = engine()
        settle()

        engine.marked(listOf(marked), played = true)
        engine.finished(finished)
        settle()

        assertEquals(listOf(finished.providerIds), trakt.api.sent.map { it.providerIds })
    }

    @Test
    fun turningOffReceivingLeavesTheServersAlone() = runTest {
        titles(trakt.movie("film"))
        trakt.connect()
        trakt.accounts.setOptions("main", TraktOptions(receivesPlays = false))
        trakt.pass()

        trakt.api.watch(MediaItemType.Movie, mapOf("imdb" to "tt-film"), "2026-12-05T20:00:00Z")
        trakt.pass()
        assertEquals(emptyList(), marked)

        trakt.accounts.setOptions("main", TraktOptions())
        trakt.sync.run("main", trakt.connection, comparesAll = true)
        assertEquals(listOf("film"), marked)
    }

    @Test
    fun syncingNowSendsWhatOtherAppsWatchedOnce() = runTest {
        titles(trakt.movie("film"), trakt.movie("other"))
        trakt.connect()
        val engine = engine()
        settle()
        titles(trakt.movie("film", "2026-12-03T20:00:00Z"), trakt.movie("other"))
        engine.resume()
        settle()
        assertEquals(emptyList(), trakt.api.sent)

        repeat(2) {
            engine.syncNow()
            settle()
        }

        assertEquals(listOf(Instant.parse("2026-12-03T20:00:00Z")), trakt.api.sent.map { it.at })
    }

    @Test
    fun syncingNowDoesNotRepeatAPlayThatWaits() = runTest {
        titles(trakt.movie("film"))
        trakt.connect()
        val engine = engine()
        settle()
        trakt.api.failure = TraktError.Offline
        titles(trakt.movie("film", "2026-12-01T09:00:00Z"))
        engine.finished(trakt.movie("film"))
        settle()

        trakt.api.failure = null
        engine.syncNow()
        settle()

        assertEquals(1, trakt.api.sent.size)
    }

    @Test
    fun syncingNowKeepsTryingAServerThatCantBeReached() = runTest {
        titles(trakt.movie("film"))
        trakt.connect()
        val engine = engine()
        settle()
        titles(trakt.movie("film", "2026-12-03T20:00:00Z"))
        trakt.connector.failingSources[server] = AppError.Unreachable
        engine.syncNow()
        settle()
        assertEquals(TraktStatus.ServersOffline, engine.status.value)

        trakt.connector.failingSources.clear()
        advanceTimeBy(2.minutes)
        settle()

        assertEquals(TraktStatus.Idle, engine.status.value)
        assertEquals(1, trakt.api.sent.size)
    }

    @Test
    fun guestServersAreLeftOut() = runTest {
        trakt.connect()
        trakt.accounts.markMerged("main", "server")
        val engine = engine()
        settle()

        engine.finished(trakt.movie("film", server = "guest/other"))
        settle()

        assertEquals(emptyList(), trakt.api.sent)
    }
}
