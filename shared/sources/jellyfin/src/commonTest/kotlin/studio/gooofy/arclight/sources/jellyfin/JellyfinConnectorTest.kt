package studio.gooofy.arclight.sources.jellyfin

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
import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.ArtworkOption
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ContentRating
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemQuery
import studio.gooofy.arclight.core.model.MarkerKind
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.MediaMarker
import studio.gooofy.arclight.core.model.SheetLayout
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.TrickplayImages
import studio.gooofy.arclight.core.model.VideoRange
import studio.gooofy.arclight.core.network.networkJson
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class JellyfinConnectorTest {
    private val requests = mutableListOf<HttpRequestData>()
    private var hasSegments = true
    private var brokenSheets = emptySet<String>()

    @Test
    fun onlyJellyfinServersAreRecognized() = runTest {
        assertEquals("jelly-id", probe("http://jelly.local")?.serverId)
        assertNull(probe("http://emby.local"))
    }

    @Test
    fun requestsAreSignedInTheAuthorizationHeader() = runTest {
        connector().libraries(session)

        val request = requests.single()
        assertEquals("/UserViews", request.url.encodedPath)
        assertEquals("user", request.url.parameters["userId"])
        assertTrue(request.headers["Authorization"]!!.endsWith("Token=\"token\""))
    }

    @Test
    fun streamsCarryJellyfinsKeyName() = runTest {
        val film = connector().item(session, ItemId("film"))

        val endpoint = connector().streamEndpoint(session, film, film.versions.single())

        assertTrue(endpoint.url.endsWith("&ApiKey=token"))
        assertEquals(setOf("Authorization"), endpoint.headers.keys)
    }

    @Test
    fun mediaSegmentsBecomeMarkers() = runTest {
        val markers = connector().item(session, ItemId("film")).details.markers

        assertEquals(listOf(MediaMarker(MarkerKind.Intro, 60.0, 90.0), MediaMarker(MarkerKind.Credits, 2_400.0, null)), markers)
    }

    @Test
    fun titlesOpenWithoutMediaSegments() = runTest {
        hasSegments = false

        assertTrue(connector().item(session, ItemId("film")).details.markers.isEmpty())
    }

    @Test
    fun copiesAreMatchedByProviderIdFromOneTitleList() = runTest {
        val connector = connector()

        val film = connector.itemsWithProviderIds(session, MediaItemType.Movie, mapOf("imdb" to "TT1"))
        val show = connector.itemsWithProviderIds(session, MediaItemType.Series, mapOf("tmdb" to "2"))
        val unknown = connector.itemsWithProviderIds(session, MediaItemType.Movie, mapOf("imdb" to "tt9"))

        assertEquals(listOf(listOf("film"), listOf("show"), emptyList()), listOf(film, show, unknown).map { items -> items.map { it.id.value } })
        assertEquals(1, requests.size)
    }

    @Test
    fun kidProfilesOnlyGetNextUpEpisodesOfAllowedShows() = runTest {
        val kid = session.copy(maxRating = ContentRating.PG)

        assertEquals(listOf("allowed"), connector().nextUp(kid, 10).map { it.id.value })
        assertEquals(listOf("allowed", "blocked"), connector().nextUp(session, 10).map { it.id.value })
    }

    @Test
    fun filtersJellyfinCantApplyMatchNothing() = runTest {
        val page = connector().items(session, ItemQuery(ItemId("movies"), filters = ItemFilters(ranges = setOf(VideoRange.DolbyVision))))

        assertEquals(0, page.totalCount)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun watchedDatesAreSentAsIsoTimes() = runTest {
        connector().setPlayed(session, ItemId("film"), played = true, Instant.parse("2025-06-07T08:09:10Z"))

        val url = requests.single().url
        assertEquals("/UserPlayedItems/film", url.encodedPath)
        assertEquals("2025-06-07T08:09:10Z", url.parameters["DatePlayed"])
    }

    @Test
    fun seekPreviewsComeAsSheetsNearestToTheUsualWidth() = runTest {
        val images = assertNotNull(sheets())

        assertEquals(SheetLayout(10, 10, 320, 180, 150, 10.0), images.layout)
        assertEquals(2, images.sheets.size)
        assertContentEquals(byteArrayOf(1), images.sheets.last())
    }

    @Test
    fun aSheetThatFailsLeavesTheOthers() = runTest {
        brokenSheets = setOf("0")

        assertEquals(listOf(null, 1), sheets()?.sheets?.map { it?.size })
    }

    @Test
    fun noPreviewsWhenEverySheetFails() = runTest {
        brokenSheets = setOf("0", "1")

        assertNull(sheets())
    }

    private suspend fun sheets(): TrickplayImages.Sheets? {
        val connector = connector()
        val film = connector.item(session, ItemId("film"))
        return connector.trickplayImages(session, film, film.versions.single()) as TrickplayImages.Sheets?
    }

    private suspend fun probe(address: String) = withContext(Dispatchers.Default) { connector().probe(address) }

    @Test
    fun onlyAdministratorsCanChangeArtwork() = runTest {
        assertTrue(connector().canChangeArtwork(session))
        assertFalse(connector().canChangeArtwork(session.copy(userId = "guest")))
    }

    @Test
    fun artworkOptionsShowSmallPreviews() = runTest {
        val options = connector().artworkOptions(session, ItemId("film"), ArtworkKind.Poster)

        assertEquals("Primary", requests.single().url.parameters["Type"])
        assertEquals(
            listOf(
                ArtworkOption("https://image.tmdb.org/t/p/original/a.jpg", "https://image.tmdb.org/t/p/w500/a.jpg", "TheMovieDb", 2000, 3000),
                ArtworkOption("https://art.example/b.jpg", "https://art.example/b-small.jpg", "Fanart"),
            ),
            options,
        )
    }

    @Test
    fun aNewBackdropReplacesTheOneOnShow() = runTest {
        connector().setArtwork(session, ItemId("film"), ArtworkKind.Backdrop, ArtworkOption("https://art.example/new.jpg", "", "Fanart"))

        val changes = requests.filter { it.method != HttpMethod.Get }
        assertEquals(listOf(HttpMethod.Post to "/Items/film/RemoteImages/Download", HttpMethod.Delete to "/Items/film/Images/Backdrop/1"), changes.map { it.method to it.url.encodedPath })
        assertEquals("https://art.example/new.jpg", changes.first().url.parameters["ImageUrl"])
    }

    @Test
    fun aNewPosterOnlyReplacesTheOldOne() = runTest {
        connector().setArtwork(session, ItemId("film"), ArtworkKind.Poster, ArtworkOption("https://art.example/new.jpg", "", null))

        assertEquals("Primary", requests.single().url.parameters["Type"])
    }

    @Test
    fun landscapeImagesAreSavedAsThumbs() = runTest {
        connector().setArtwork(session, ItemId("film"), ArtworkKind.Landscape, ArtworkOption("https://art.example/new.jpg", "", null))

        assertEquals("Thumb", requests.single().url.parameters["Type"])
    }

    private fun connector() = JellyfinConnector(
        HttpClient(MockEngine { request -> requests += request; respondTo(request) }) {
            expectSuccess = true
            install(ContentNegotiation) { json(networkJson) }
        },
        ClientInfo("Arclight", "1", "Test", "en"),
    )

    private fun MockRequestHandleScope.respondTo(request: HttpRequestData) = when (request.url.encodedPath) {
        "/System/Info/Public" ->
            if (request.url.host == "jelly.local") json("""{"Id":"jelly-id","ProductName":"Jellyfin Server"}""") else json("""{"Id":"emby-id"}""")
        "/UserViews" -> json("""{"Items":[]}""")
        "/Items/film" -> json(if (requests.any { it.method == HttpMethod.Post }) FILM.replace(BACKDROPS, """["new","a","b"]""") else FILM)
        "/Users/user" -> json("""{"Id":"user","Name":"Admin","Policy":{"IsAdministrator":true}}""")
        "/Users/guest" -> json("""{"Id":"guest","Name":"Guest","Policy":{"IsAdministrator":false}}""")
        "/Items/film/RemoteImages" -> json(REMOTE_IMAGES)
        "/Items/film/RemoteImages/Download", "/Items/film/Images/Backdrop/1" -> respond("", HttpStatusCode.NoContent)
        "/MediaSegments/film" -> if (hasSegments) json(SEGMENTS) else respondError(HttpStatusCode.NotFound)
        "/Items" -> json(if (request.url.parameters["Ids"] == null) TITLES else """{"Items":[{"Id":"kids-show","Type":"Series"}],"TotalRecordCount":1}""")
        "/Shows/NextUp" -> json(NEXT_UP)
        "/UserPlayedItems/film" -> json("{}")
        "/Videos/film/Trickplay/320/0.jpg" -> sheet("0")
        "/Videos/film/Trickplay/320/1.jpg" -> sheet("1")
        else -> respondError(HttpStatusCode.NotFound)
    }

    private fun MockRequestHandleScope.sheet(name: String) =
        if (name in brokenSheets) respondError(HttpStatusCode.InternalServerError) else respond(byteArrayOf(name.toByte()))

    private fun MockRequestHandleScope.json(body: String) =
        respond(body, headers = headersOf(HttpHeaders.ContentType, "application/json"))

    private val session = SourceSession(SourceId("s"), SourceKind.Jellyfin, "Jellyfin", "http://jelly.local", "user", "token", "device")

    private companion object {
        const val BACKDROPS = """["a","b"]"""
        const val REMOTE_IMAGES = """{"Images":[{"Url":"https://image.tmdb.org/t/p/original/a.jpg","ProviderName":"TheMovieDb","Width":2000,"Height":3000},
            {"Url":"https://art.example/b.jpg","ThumbnailUrl":"https://art.example/b-small.jpg","ProviderName":"Fanart"},{"ProviderName":"Broken"}]}"""
        const val FILM = """{"Id":"film","Type":"Movie","BackdropImageTags":["a","b"],"MediaSources":[{"Id":"v","Container":"mkv"}],"Trickplay":{"v":{
            "640":{"Width":640,"Height":360,"TileWidth":10,"TileHeight":10,"ThumbnailCount":150,"Interval":10000},
            "320":{"Width":320,"Height":180,"TileWidth":10,"TileHeight":10,"ThumbnailCount":150,"Interval":10000}}}}"""
        const val SEGMENTS = """{"Items":[{"Type":"Intro","StartTicks":600000000,"EndTicks":900000000},
            {"Type":"Recap","StartTicks":0,"EndTicks":100},{"Type":"Outro","StartTicks":24000000000,"EndTicks":25000000000}]}"""
        const val TITLES = """{"Items":[{"Id":"film","Type":"Movie","ProviderIds":{"Imdb":"tt1"}},
            {"Id":"show","Type":"Series","ProviderIds":{"Tmdb":"2"}}],"TotalRecordCount":2}"""
        const val NEXT_UP = """{"Items":[{"Id":"allowed","Type":"Episode","SeriesId":"kids-show"},
            {"Id":"blocked","Type":"Episode","SeriesId":"adult-show"}],"TotalRecordCount":2}"""
    }
}
