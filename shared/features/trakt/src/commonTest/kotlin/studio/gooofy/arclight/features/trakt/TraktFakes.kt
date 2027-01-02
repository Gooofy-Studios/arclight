package studio.gooofy.arclight.features.trakt

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.player.ListedTitle
import studio.gooofy.arclight.core.player.TitleList
import studio.gooofy.arclight.core.player.TitleRatings
import studio.gooofy.arclight.core.storage.AccountSync
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.trakt.data.TraktAccounts
import studio.gooofy.arclight.features.trakt.data.TraktClient
import studio.gooofy.arclight.features.trakt.data.TraktLists
import studio.gooofy.arclight.features.trakt.data.TraktStateStore
import studio.gooofy.arclight.features.trakt.data.TraktSync
import studio.gooofy.arclight.features.trakt.domain.HistoryPlay
import studio.gooofy.arclight.features.trakt.domain.LocalWatch
import studio.gooofy.arclight.features.trakt.domain.RatedTitle
import studio.gooofy.arclight.features.trakt.domain.RemoteWatch
import studio.gooofy.arclight.features.trakt.domain.TraktActivities
import studio.gooofy.arclight.features.trakt.domain.TraktApi
import studio.gooofy.arclight.features.trakt.domain.TraktConnection
import studio.gooofy.arclight.features.trakt.domain.TraktDeviceCode
import studio.gooofy.arclight.features.trakt.domain.TraktError
import studio.gooofy.arclight.features.trakt.domain.TraktException
import studio.gooofy.arclight.features.trakt.domain.TraktTokens
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

val CONNECTED_AT = Instant.parse("2026-12-01T10:00:41Z")
val EXPIRES_AT = CONNECTED_AT + 7.days

fun Instant.toWholeMinute(): Instant = Instant.fromEpochSeconds(epochSeconds / 60 * 60)

class FakeTraktApi : TraktApi {
    private data class Play(val id: Long, val watch: RemoteWatch)

    private var plays = emptyList<Play>()
    private var nextId = 1L
    private var changes = 0
    private val showIds = mutableMapOf<Map<String, String>, Long>()

    var failure: TraktError? = null
    var losesResponses = false
    var validAccess = "access"
    var validRefresh = "refresh"
    var titles = listOf<ListedTitle>()
    var listActivity = "lists"
    val sent = mutableListOf<LocalWatch>()
    val refreshes = mutableListOf<String>()
    val ratings = mutableMapOf<RatedTitle, TitleRatings>()
    val ratingRequests = mutableListOf<RatedTitle>()
    var watchedRequests = 0
    var activityRequests = 0
    var revoked: String? = null
    var isCodeApproved = false

    fun watchedAt(id: String): List<Instant> = plays.filter { it.watch.id == id }.map { it.watch.at }

    fun watch(type: MediaItemType, providerIds: Map<String, String>, at: String, season: Int? = null, episode: Int? = null) {
        add(RemoteWatch(type, traktId(providerIds), providerIds, Instant.parse(at), season, episode))
    }

    override suspend fun deviceCode() = TraktDeviceCode("device", "ABCD1234", "https://trakt.tv/activate", 5.seconds, 600.seconds)

    override suspend fun deviceTokens(code: String): TraktTokens? = answer { if (isCodeApproved) exchange(code, verifier = "") else null }

    override suspend fun exchange(code: String, verifier: String): TraktTokens = answer { TraktTokens(validAccess, validRefresh, EXPIRES_AT) }

    override suspend fun refresh(refreshToken: String): TraktTokens = answer {
        refreshes += refreshToken
        if (refreshToken != validRefresh) throw TraktException(TraktError.InvalidGrant)
        validRefresh += "+"
        validAccess += "+"
        TraktTokens(validAccess, validRefresh, EXPIRES_AT + 7.days)
    }

    override suspend fun revoke(accessToken: String) {
        revoked = accessToken
    }

    override suspend fun username(accessToken: String): String = authorized(accessToken) { "sam" }

    override suspend fun activities(accessToken: String): TraktActivities {
        activityRequests++
        return authorized(accessToken) { TraktActivities("$changes", listActivity) }
    }

    override suspend fun watched(accessToken: String): List<RemoteWatch> = authorized(accessToken) {
        watchedRequests++
        plays.groupBy { it.watch.id }.values.map { same -> same.maxBy { it.watch.at }.watch }
    }

    override suspend fun plays(accessToken: String, title: RemoteWatch, from: Instant, to: Instant): List<HistoryPlay> = authorized(accessToken) {
        plays.filter { it.watch.traktId == title.traktId && it.watch.type == title.type && it.watch.at in from..to }
            .map { HistoryPlay(it.id, it.watch.at, it.watch.season, it.watch.episode) }
    }

    override suspend fun addPlays(accessToken: String, plays: List<LocalWatch>) = authorized(accessToken) {
        plays.forEach { play ->
            sent += play
            val type = if (play.type == MediaItemType.Movie) play.type else MediaItemType.Series
            add(RemoteWatch(type, traktId(play.providerIds), play.providerIds, play.at!!, play.season, play.episode))
        }
        if (losesResponses) throw TraktException(TraktError.Offline)
    }

    override suspend fun removePlays(accessToken: String, ids: List<Long>) = authorized(accessToken) {
        plays = plays.filterNot { it.id in ids }
        changes++
        Unit
    }

    override suspend fun lists(accessToken: String): List<TitleList> = authorized(accessToken) { listOf(TitleList("7", "Noir")) }

    override suspend fun titles(accessToken: String, listId: String): List<ListedTitle> = authorized(accessToken) { titles }

    override suspend fun ratings(title: RatedTitle): TitleRatings = answer {
        ratingRequests += title
        ratings[title] ?: TitleRatings()
    }

    private fun add(watch: RemoteWatch) {
        plays = plays + Play(nextId++, watch.copy(at = watch.at.toWholeMinute()))
        changes++
    }

    private fun traktId(providerIds: Map<String, String>): Long = showIds.getOrPut(providerIds) { showIds.size + 1L }

    private inline fun <T> authorized(accessToken: String, result: () -> T): T = answer {
        if (accessToken != validAccess) throw TraktException(TraktError.SignedOut)
        result()
    }

    private inline fun <T> answer(result: () -> T): T {
        failure?.let { throw TraktException(it) }
        return result()
    }
}

class TraktHarness(vararg serverIds: String = arrayOf("server")) {
    val sources = TestSources(*serverIds.map { testSession(it) }.toTypedArray())
    val connector = sources.connector
    val api = FakeTraktApi()
    var clock = CONNECTED_AT
    var accountSync = AccountSync.None
    val accounts = TraktAccounts(sources.secrets, sources.profiles)
    val preferences = InMemoryPreferenceStore()
    val states = TraktStateStore(preferences)
    val client = TraktClient(api, accounts, { accountSync.sync() }) { clock }
    val lists = TraktLists(client)
    val sync = TraktSync(client, accounts, states, sources.access, sources.sessionStore, { accountSync.sync() })

    val connection: TraktConnection get() = accounts.connection("main")!!

    fun connect() = accounts.connect("main", TraktConnection("connection", "sam", TraktTokens("access", "refresh", EXPIRES_AT), CONNECTED_AT))

    suspend fun pass() = sync.run("main", connection)

    fun movie(id: String, playedAt: String? = null, server: String = "server") = testItem(
        id, sourceId = SourceId(server), type = MediaItemType.Movie,
        played = playedAt != null, lastPlayedAt = playedAt?.let(Instant::parse), providerIds = mapOf("imdb" to "tt-$id"),
    )

    fun show(id: String) = testItem(id, type = MediaItemType.Series, providerIds = mapOf("tvdb" to "tv-$id"))

    fun episode(show: String, season: Int, number: Int, playedAt: String? = null) = testItem(
        "$show-s${season}e$number", type = MediaItemType.Episode, played = playedAt != null, lastPlayedAt = playedAt?.let(Instant::parse),
        details = MediaDetails(seriesId = ItemId(show)), seasonNumber = season, episodeNumber = number,
    )
}
