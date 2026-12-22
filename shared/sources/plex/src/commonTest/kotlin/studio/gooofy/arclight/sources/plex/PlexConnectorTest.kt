package studio.gooofy.arclight.sources.plex

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.AuthRequest
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ContentRating
import studio.gooofy.arclight.core.model.Conversion
import studio.gooofy.arclight.core.model.HdrFormat
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemQuery
import studio.gooofy.arclight.core.model.MarkerKind
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.MediaMarker
import studio.gooofy.arclight.core.model.PlaybackEvent
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.TranscodeRequest
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.model.WatchState
import studio.gooofy.arclight.core.network.networkJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlexConnectorTest {
    private val requests = mutableListOf<HttpRequestData>()
    private var answeringHosts = setOf("192-168-1-5.abc.plex.direct", "192.168.1.5", "81-2-3-4.abc.plex.direct", "relay.abc.plex.direct")

    @Test
    fun theHomeAddressIsPreferredAndTheRelayIsNotRemembered() = runTest {
        val session = authenticate()

        assertEquals("https://192-168-1-5.abc.plex.direct:32400", session.baseUrl)
        assertEquals(listOf(session.baseUrl, "http://192.168.1.5:32400", "https://81-2-3-4.abc.plex.direct:32400"), session.addresses)
        assertEquals("server-token" to "account", session.accessToken to session.accountToken)
        assertEquals("den-id" to "Ahmed", session.serverId to session.username)
    }

    @Test
    fun theRelayIsTheLastResort() = runTest {
        answeringHosts = setOf("relay.abc.plex.direct")

        assertEquals("https://relay.abc.plex.direct:8443", authenticate().baseUrl)
    }

    @Test
    fun aServerTheAccountCantOpenIsRefused() = runTest {
        val error = assertFailsWith<AppException> { authenticate(serverId = "other") }.error

        assertEquals(AppError.NoServerAccess, error)
    }

    @Test
    fun homeUsersSignInWithTheirPin() = runTest {
        assertEquals(listOf("Ahmed" to false, "Kid" to true), connector().users(session).map { it.name to it.hasPassword })

        val kid = withContext(Dispatchers.Default) { connector().signIn(session, "Kid", "1234", "device-kid") }
        val error = assertFailsWith<AppException> { connector().signIn(session, "Kid", "9999", "device-kid") }.error

        assertEquals("kid-token", kid.accountToken)
        assertEquals(AppError.WrongPin, error)
    }

    @Test
    fun filmsCarryVersionsMarkersAndIds() = runTest {
        val film = connector().item(session, ItemId("1"))

        assertEquals(mapOf("imdb" to "tt1", "tmdb" to "2"), film.providerIds)
        assertEquals(listOf(MediaMarker(MarkerKind.Intro, 60.0, 90.0), MediaMarker(MarkerKind.Credits, 5_000.0, null)), film.details.markers)
        assertEquals(6.5 to 83, film.details.communityRating to film.details.criticRating)
        val version = film.versions.single()
        assertEquals(HdrFormat.DolbyVision to 8, version.video?.hdrFormat to version.video?.dvProfile?.profile)
        assertEquals("dts", version.audio.single().codec)
        assertEquals(listOf(false, true), version.textSubtitles.map { it.isExternal })
        assertEquals(listOf("English, SDH", "English Forced"), version.textSubtitles.map { it.title })
        assertEquals(1, version.imageSubtitles.size)
        assertFalse(film.canBeFavorite)
    }

    @Test
    fun watchedShowsNeedEveryEpisodeWatched() = runTest {
        connector().items(session, showQuery(WatchState.Watched))
        connector().items(session, showQuery(WatchState.InProgress))

        assertEquals("0", requests[0].url.parameters["unwatchedLeaves"])
        assertEquals("1" to "1", requests[1].url.parameters["viewedLeafCount>"] to requests[1].url.parameters["unwatchedLeaves"])
        assertEquals("/library/sections/2/all", requests[0].url.encodedPath)
    }

    @Test
    fun picksKeepShowsWithUnwatchedEpisodes() = runTest {
        connector().unwatchedPicks(session, limit = 5)

        val filters = requests.associate { it.url.parameters["type"] to (it.url.parameters["unwatched"] to it.url.parameters["unwatchedLeaves"]) }
        assertEquals(mapOf<String?, Pair<String?, String?>>("1" to ("1" to null), "2" to (null to "1")), filters)
    }

    @Test
    fun kidsOnlySeeAllowedRatings() = runTest {
        val kid = session.copy(maxRating = ContentRating.PG)

        val found = connector().similar(kid, ItemId("1"), limit = 5)
        connector().items(kid, showQuery(WatchState.Unwatched))

        assertEquals(listOf("allowed"), found.map { it.id.value })
        assertEquals("G,TV-G,TV-Y,PG,TV-PG,TV-Y7,TV-Y7-FV", requests.last().url.parameters["contentRating"])
    }

    @Test
    fun progressIsReportedWithTheLength() = runTest {
        connector().reportPlayback(session, PlaybackReport(PlaybackEvent.Progress, "play", ItemId("1"), VersionId("10"), 12.5, true, false, 7_200.0))

        val parameters = requests.single().url.parameters
        assertEquals(listOf("paused", "12500", "7200000"), listOf("state", "time", "duration").map(parameters::get))
        assertEquals("play", requests.single().headers["X-Plex-Session-Identifier"])
    }

    @Test
    fun conversionsAreDecidedBeforeTheyStart() = runTest {
        val film = connector().item(session, ItemId("1"))
        requests.clear()

        val request = TranscodeRequest("play", Conversion(3_000_000, 720), audioStreamIndex = 1, burnedSubtitleIndex = 4)
        val endpoint = connector().transcodeEndpoint(session, film, film.versions.single(), request)

        val (selection, decision) = requests.takeLast(2)
        assertEquals(HttpMethod.Put, selection.method)
        assertEquals("101" to "104", selection.url.parameters["audioStreamID"] to selection.url.parameters["subtitleStreamID"])
        assertTrue(decision.url.encodedPath.endsWith("/decision"))
        assertEquals("burn" to "3000", decision.url.parameters["subtitles"] to decision.url.parameters["maxVideoBitrate"])
        assertTrue("/start.m3u8?" in endpoint.url && "X-Plex-Token=server-token" in endpoint.url)
    }

    @Test
    fun builtInSubtitlesArriveWholeAndStopTheirConversion() = runTest {
        val film = connector().item(session, ItemId("1"))
        val version = film.versions.single()
        val (builtIn, external) = version.textSubtitles

        val text = connector().subtitles(session, connector().subtitleEndpoint(session, film, version, builtIn))
        assertEquals("WEBVTT first\n\nWEBVTT second", text)
        assertTrue(requests.last().url.encodedPath.endsWith("/stop"))
        assertEquals("EXTERNAL", connector().subtitles(session, connector().subtitleEndpoint(session, film, version, external)))
    }

    @Test
    fun serversWithoutPreviewsHaveNone() = runTest {
        val film = connector().item(session, ItemId("1"))

        assertNull(connector().trickplayImages(session, film, film.versions.single()))
    }

    private fun showQuery(state: WatchState) =
        ItemQuery(ItemId("section/show/2"), itemTypes = setOf(MediaItemType.Series), filters = ItemFilters(watchState = state))

    private suspend fun authenticate(serverId: String = "den-id"): SourceSession = withContext(Dispatchers.Default) {
        connector().authenticate(AuthRequest("", "", "", "device", "account", serverId))
    }

    private fun connector(): PlexConnector {
        val http = HttpClient(MockEngine { request ->
            requests += request
            respondTo(request)
        }) {
            expectSuccess = true
            install(ContentNegotiation) { json(networkJson) }
        }
        val client = ClientInfo("Arclight", "1.0", "Phone", "en")
        return PlexConnector(http, client, PlexAccount(http, client))
    }

    private fun MockRequestHandleScope.respondTo(request: HttpRequestData) = when (val path = request.url.encodedPath) {
        "/api/v2/resources" -> json(RESOURCES)
        "/api/v2/user" -> json("""{"uuid":"user","title":"Ahmed"}""")
        "/api/v2/home/users" -> json("""{"users":[{"uuid":"user","title":"Ahmed"},{"uuid":"kid","title":"Kid","protected":true}]}""")
        "/api/v2/home/users/kid/switch" ->
            if (request.url.parameters["pin"] == "1234") json("""{"uuid":"kid","title":"Kid","authToken":"kid-token"}""") else respondError(HttpStatusCode.Forbidden)
        "/identity" -> if (request.url.host in answeringHosts) json("""{"MediaContainer":{"machineIdentifier":"den-id"}}""") else respondError(HttpStatusCode.BadGateway)
        "/library/metadata/1" -> json(FILM)
        "/library/metadata/1/similar" -> json(SIMILAR)
        "/library/sections/2/all" -> json("""{"MediaContainer":{"size":0}}""")
        "/library/streams/103" -> respond("EXTERNAL")
        "$TRANSCODE/start.m3u8" -> respond("""#EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="vtt",URI="session/x/vtt/index.m3u8"""")
        "$TRANSCODE/session/x/vtt/index.m3u8" -> respond("#EXTM3U\n00000.vtt\n00001.vtt\n")
        "$TRANSCODE/session/x/vtt/00000.vtt" -> respond("WEBVTT first")
        "$TRANSCODE/session/x/vtt/00001.vtt" -> respond("WEBVTT second")
        else -> if (path.endsWith("/indexes/sd")) respondError(HttpStatusCode.NotFound) else json("{}")
    }

    private fun MockRequestHandleScope.json(body: String) =
        respond(body, headers = headersOf(HttpHeaders.ContentType, "application/json"))

    private val session = SourceSession(
        SourceId("s"), SourceKind.Plex, "Den", "http://plex.local", "user", "server-token", "device", serverId = "den-id", accountToken = "account",
    )

    private companion object {
        const val TRANSCODE = "/video/:/transcode/universal"
        const val RESOURCES = """[{"name":"Phone","clientIdentifier":"phone","provides":"player"},
            {"name":"Den","clientIdentifier":"den-id","provides":"server","accessToken":"server-token","connections":[
            {"protocol":"https","address":"fd00::1","port":32400,"uri":"https://fd00--1.abc.plex.direct:32400","local":true,"relay":false,"IPv6":true},
            {"protocol":"https","address":"192.168.1.5","port":32400,"uri":"https://192-168-1-5.abc.plex.direct:32400","local":true,"relay":false,"IPv6":false},
            {"protocol":"https","address":"81.2.3.4","port":32400,"uri":"https://81-2-3-4.abc.plex.direct:32400","local":false,"relay":false,"IPv6":false},
            {"protocol":"https","address":"5.6.7.8","port":8443,"uri":"https://relay.abc.plex.direct:8443","local":false,"relay":true,"IPv6":false}]}]"""
        const val FILM = """{"MediaContainer":{"size":1,"Metadata":[{"ratingKey":"1","type":"movie","title":"Film","duration":7200000,
            "Guid":[{"id":"imdb://tt1"},{"id":"tmdb://2"}],
            "Rating":[{"image":"imdb://image.rating","value":6.5,"type":"audience"},{"image":"rottentomatoes://image.rating.ripe","value":8.3,"type":"critic"}],
            "Marker":[{"type":"intro","startTimeOffset":60000,"endTimeOffset":90000},{"type":"credits","startTimeOffset":5000000,"endTimeOffset":5100000}],
            "Media":[{"id":10,"container":"mkv","bitrate":20000,"Part":[{"id":11,"key":"/library/parts/11/file.mkv","file":"/films/Film.mkv","Stream":[
            {"id":100,"streamType":1,"index":0,"codec":"hevc","DOVIPresent":true,"DOVIProfile":8,"DOVIBLCompatID":1},
            {"id":101,"streamType":2,"index":1,"codec":"dca"},
            {"id":102,"streamType":3,"index":2,"codec":"srt","title":"SDH","displayTitle":"English"},
            {"id":103,"streamType":3,"codec":"srt","title":"Forced","displayTitle":"English Forced","key":"/library/streams/103"},
            {"id":104,"streamType":3,"index":4,"codec":"pgs"}]}]}]}]}}"""
        const val SIMILAR = """{"MediaContainer":{"size":2,"Metadata":[{"ratingKey":"allowed","type":"movie","contentRating":"PG"},
            {"ratingKey":"blocked","type":"movie","contentRating":"R"}]}}"""
    }
}
