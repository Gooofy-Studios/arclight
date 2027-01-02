package studio.gooofy.arclight.features.trakt

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.network.networkJson
import studio.gooofy.arclight.core.player.TitleRatings
import studio.gooofy.arclight.features.trakt.data.KtorTraktApi
import studio.gooofy.arclight.features.trakt.data.TraktApp
import studio.gooofy.arclight.features.trakt.domain.LocalWatch
import studio.gooofy.arclight.features.trakt.domain.RatedTitle
import studio.gooofy.arclight.features.trakt.domain.TraktError
import studio.gooofy.arclight.features.trakt.domain.TraktException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class KtorTraktApiTest {
    private val requests = mutableListOf<HttpRequestData>()

    private fun api(answer: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData): KtorTraktApi {
        val engine = MockEngine { request ->
            requests += request
            answer(request)
        }
        val http = HttpClient(engine) {
            expectSuccess = true
            install(ContentNegotiation) { json(networkJson) }
        }
        return KtorTraktApi(http, TraktApp("client", "Arclight/1")) { CONNECTED_AT }
    }

    private fun MockRequestHandleScope.json(body: String, vararg headers: Pair<String, String>) =
        respond(body, headers = headersOf(*(headers.toList() + ("Content-Type" to "application/json")).map { it.first to listOf(it.second) }.toTypedArray()))

    @Test
    fun aDeviceCodeWaitsUntilItIsApproved() = runTest {
        var isApproved = false
        val api = api { request ->
            when {
                request.url.encodedPath.endsWith("device/code") -> json("""{"device_code":"long","user_code":"5055CC52","verification_url":"https://trakt.tv/activate","expires_in":600,"interval":5}""")
                isApproved -> json("""{"access_token":"access","refresh_token":"refresh","expires_in":86400,"created_at":1}""")
                else -> respond("", HttpStatusCode.BadRequest)
            }
        }

        val device = api.deviceCode()
        assertEquals("5055CC52", device.userCode)
        assertEquals(null, api.deviceTokens(device.code))
        isApproved = true
        assertEquals("access", api.deviceTokens(device.code)?.access)
        assertEquals("""{"client_id":"client","code":"long"}""", requests.last().body.toByteArray().decodeToString())
    }

    @Test
    fun watchedTitlesAreReadPageByPage() = runTest {
        val api = api { request ->
            val page = request.url.parameters["page"]!!.toInt()
            when {
                "shows" in request.url.encodedPath && request.url.parameters["extended"] != "progress" -> json("""[{"show":{"ids":{"trakt":9,"tvdb":5}}}]""")
                "shows" in request.url.encodedPath -> json("""[{"show":{"ids":{"trakt":9,"tvdb":5}},"seasons":[{"number":1,"episodes":[{"number":2,"plays":1,"last_watched_at":"2026-01-02T00:00:00.000Z"}]}]}]""")
                page <= 2 -> json("""[{"plays":1,"last_watched_at":"2026-01-01T00:00:00.000Z","movie":{"title":"A","ids":{"trakt":$page,"imdb":"tt$page"}}}]""", "X-Pagination-Page" to "$page")
                else -> json("[]", "X-Pagination-Page" to "$page")
            }
        }

        val watched = api.watched("token")

        assertEquals(listOf("m1", "m2", "e9.1.2"), watched.map { it.id })
        assertEquals(mapOf("tvdb" to "5"), watched.last().providerIds)
        assertEquals(4, requests.size)
        with(requests.first().headers) {
            assertEquals("Bearer token", get("Authorization"))
            assertEquals("2", get("trakt-api-version"))
            assertEquals("client", get("trakt-api-key"))
        }
    }

    @Test
    fun ratingsNeedNoSignIn() = runTest {
        val api = api { request ->
            if ("shows" in request.url.encodedPath) json("""{"imdb":{"rating":9.5},"rotten_tomatoes":{"rating":null,"user_rating":null}}""")
            else json("""{"imdb":{"rating":9.3},"rotten_tomatoes":{"rating":89,"state":"fresh","user_rating":98,"user_state":"upright"}}""")
        }

        assertEquals(TitleRatings(9.3, 89, 98), api.ratings(RatedTitle.Movie("tt1")))
        assertEquals(TitleRatings(9.5), api.ratings(RatedTitle.Show("tt2")))
        assertEquals(TitleRatings(9.5), api.ratings(RatedTitle.Episode("tt2", 5, 14)))
        assertEquals(listOf("/movies/tt1/ratings", "/shows/tt2/ratings", "/shows/tt2/seasons/5/episodes/14/ratings"), requests.map { it.url.encodedPath })
        assertEquals("all", requests.first().url.parameters["extended"])
        assertEquals("client", requests.first().headers["trakt-api-key"])
        assertEquals(null, requests.first().headers["Authorization"])
    }

    @Test
    fun aTitleWithoutAUsableDateStillCountsAsWatched() = runTest {
        val api = api { request ->
            if ("shows" in request.url.encodedPath) json("[]")
            else json("""[{"last_watched_at":"unknown","movie":{"ids":{"trakt":1}}},{"last_watched_at":null,"movie":{"ids":{"trakt":2}}},{"last_watched_at":"2026-01-01T00:00:00.000Z","movie":{"ids":{"trakt":3}}}]""")
        }

        assertEquals(listOf(Instant.DISTANT_PAST, Instant.DISTANT_PAST, Instant.parse("2026-01-01T00:00:00Z")), api.watched("token").map { it.at })
    }

    @Test
    fun playsAreGroupedByShowAndSeason() = runTest {
        val at = Instant.parse("2026-01-01T20:00:00.123Z")
        val show = mapOf("tvdb" to "5")
        val plays = listOf(
            LocalWatch(MediaItemType.Movie, mapOf("imdb" to "tt1", "tmdb" to "3"), at),
            LocalWatch(MediaItemType.Episode, show, at, 1, 1),
            LocalWatch(MediaItemType.Episode, show, at, 1, 2),
        )

        api { json("{}") }.addPlays("token", plays)

        val time = "2026-01-01T20:00:00Z"
        assertEquals(
            """{"movies":[{"ids":{"imdb":"tt1","tmdb":3},"watched_at":"$time"}],"shows":[{"ids":{"tvdb":5},"seasons":[{"number":1,"episodes":[{"number":1,"watched_at":"$time"},{"number":2,"watched_at":"$time"}]}]}]}""",
            requests.single().body.toByteArray().decodeToString(),
        )
    }

    @Test
    fun failuresSayWhatToDoNext() = runTest {
        suspend fun error(status: Int, body: String = "", vararg headers: Pair<String, List<String>>) = assertFailsWith<TraktException> {
            api { respond(body, HttpStatusCode.fromValue(status), headersOf(*headers)) }.activities("token")
        }.error

        assertEquals(TraktError.Busy(12.seconds), error(429, "", "Retry-After" to listOf("12")))
        assertEquals(TraktError.Busy(null), error(429))
        assertEquals(TraktError.Busy(null), error(503))
        assertEquals(TraktError.SignedOut, error(401))
        assertEquals(TraktError.InvalidGrant, error(400, """{"error":"invalid_grant"}"""))
        assertEquals(TraktError.LimitReached, error(420))
        assertEquals(TraktError.Rejected, error(422))
    }

    @Test
    fun codesAndTokensStayOutOfTheAddress() = runTest {
        api { json("""{"access_token":"a","refresh_token":"r","expires_in":60}""") }.exchange("secret-code", "verifier")

        assertEquals("https://auth.trakt.tv/oauth/token", requests.single().url.toString())
    }
}
