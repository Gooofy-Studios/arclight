package studio.gooofy.arclight.sources.emby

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
import io.ktor.http.Parameters
import io.ktor.http.Url
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.ArtworkOption
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ContentRating
import studio.gooofy.arclight.core.model.Conversion
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemQuery
import studio.gooofy.arclight.core.model.LibraryType
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.Suggestion
import studio.gooofy.arclight.core.model.SuggestionReason
import studio.gooofy.arclight.core.model.TranscodeRequest
import studio.gooofy.arclight.core.model.TrickplayImages
import studio.gooofy.arclight.core.model.UserData
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.network.networkJson
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class EmbyConnectorTest {
    private val requests = mutableListOf<HttpRequestData>()

    @Test
    fun kidProfilesOnlyGetHomeRowsTheServerFiltersByRating() = runTest {
        val kid = session.copy(maxRating = ContentRating.PG)

        connector().continueWatching(kid, 10)
        connector().recentlyAdded(kid, 10, ItemId("movies"))
        connector().continueWatching(session, 10)

        val (resume, latest, adult) = requests.map { it.url }
        assertEquals("/Users/user/Items", resume.encodedPath)
        assertEquals("IsResumable", resume.parameters["Filters"])
        assertEquals("PG", resume.parameters["MaxOfficialRating"])
        assertEquals("/Users/user/Items", latest.encodedPath)
        assertEquals("PG", latest.parameters["MaxOfficialRating"])
        assertEquals("/Users/user/Items/Resume", adult.encodedPath)
        assertNull(adult.parameters["MaxOfficialRating"])
    }

    @Test
    fun picksAreUnwatchedSuggestionsWithTheirReason() = runTest {
        val picks = connector().unwatchedPicks(session, 10).associate { it.id.value to it.suggestion }

        val because = Suggestion(SuggestionReason.Watched, "Superman")
        assertEquals(mapOf("similar" to because, "suggested" to Suggestion()), picks)
    }

    @Test
    fun picksAreRandomWhenTheServerHasNoSuggestions() = runTest {
        connector().unwatchedPicks(session.copy(userId = "new"), 10)
        connector().unwatchedPicks(session.copy(maxRating = ContentRating.PG), 10)

        val paths = requests.map { it.url.encodedPath }.filterNot { it.endsWith("Recommendations") }
        assertEquals(listOf("/Users/new/Suggestions", "/Users/new/Items", "/Users/user/Items"), paths)
        assertEquals("Random", requests.last().url.parameters["SortBy"])
    }

    @Test
    fun aJellyfinServerIsNotEmby() = runTest {
        assertNull(probe("http://jellyfin.local"))
        assertEquals("emby-id", probe("http://emby.local")?.serverId)
    }

    @Test
    fun itemsAskForTheLastPlayedDate() = runTest {
        connector().items(session, ItemQuery(parentId = ItemId("movies")))

        assertTrue("UserDataLastPlayedDate" in requests.first().url.parameters["Fields"]!!.split(","))
    }

    @Test
    fun markingAsWatchedCanKeepAnEarlierDate() = runTest {
        connector().setPlayed(session, ItemId("film"), played = true, Instant.parse("2025-06-07T08:09:10.500Z"))
        connector().setPlayed(session, ItemId("film"), played = true)

        val (dated, undated) = requests.map { it.url }
        assertEquals("/Users/user/PlayedItems/film", dated.encodedPath)
        assertEquals("20250607080910", dated.parameters["DatePlayed"])
        assertNull(undated.parameters["DatePlayed"])
    }

    @Test
    fun collectionsShowAPosterCollageInsteadOfTheServerArt() = runTest {
        val items = connector().items(session, ItemQuery(parentId = ItemId("movies"), itemTypes = setOf(MediaItemType.Collection))).items

        val art = items.single { it.id.value == "art" }
        assertEquals(listOf(poster("m1"), poster("m2")), art.collageUrls)
        assertNull(art.posterUrl)
        assertEquals(listOf(poster("m1"), poster("m2")), items.single { it.id.value == "bare" }.collageUrls)
    }

    @Test
    fun collectionsKeepTheServerArtWhenTheCollageFails() = runTest {
        val items = connector().items(session, ItemQuery(parentId = ItemId("movies"), itemTypes = setOf(MediaItemType.Collection))).items

        val broken = items.single { it.id.value == "broken" }
        assertTrue(broken.collageUrls.isEmpty())
        assertEquals(poster("broken"), broken.posterUrl)
    }

    @Test
    fun playlistsKeepTheServerOrder() = runTest {
        val items = connector().playlistItems(session, ItemId("list"))

        assertEquals(listOf("e4", "avengers"), items.map { it.id.value })
        assertEquals(listOf(MediaItemType.Episode, MediaItemType.Movie), items.map { it.type })
    }

    @Test
    fun thePlaylistsViewBecomesAPlaylistsLibrary() = runTest {
        val libraries = connector().libraries(session)

        assertEquals(listOf(LibraryType.Movies, LibraryType.Playlists), libraries.map { it.type })
    }

    @Test
    fun upNextSkipsUnnumberedSeasonExtras() = runTest {
        val finale = testEpisode("finale", number = 22)

        val next = connector().nextEpisode(session, finale)

        assertEquals("s2e1", next?.id?.value)
    }

    @Test
    fun previousEpisodeIsTheOneBeforeInTheShow() = runTest {
        val premiere = testEpisode("s2e1", number = 1)

        val previous = connector().previousEpisode(session, premiere)

        assertEquals("finale", previous?.id?.value)
    }

    @Test
    fun theFirstEpisodeHasNoPreviousEpisode() = runTest {
        val pilot = testEpisode("pilot", number = 1)

        assertEquals(null, connector().previousEpisode(session, pilot))
    }

    @Test
    fun remuxCopiesTheVideoIntoFragmentedMp4Segments() = runTest {
        val conversion = Conversion(maxBitrate = null, maxHeight = null, copiedVideoCodec = "hevc", audioChannels = 6)

        val parameters = transcodeParameters(conversion)

        assertEquals("hevc", parameters["VideoCodec"])
        assertEquals("true", parameters["AllowVideoStreamCopy"])
        assertEquals("aac", parameters["AudioCodec"])
        assertEquals("false", parameters["AllowAudioStreamCopy"])
        assertEquals("6", parameters["TranscodingMaxAudioChannels"])
        assertEquals("mp4", parameters["SegmentContainer"])
        assertEquals(null, parameters["VideoBitrate"])
    }

    @Test
    fun conversionEncodesH264IntoTransportStreamSegments() = runTest {
        val parameters = transcodeParameters(Conversion(maxBitrate = 4_000_000, maxHeight = 720))

        assertEquals("h264", parameters["VideoCodec"])
        assertEquals("false", parameters["AllowVideoStreamCopy"])
        assertEquals("ts", parameters["SegmentContainer"])
        assertEquals("3808000", parameters["VideoBitrate"])
        assertEquals("720", parameters["MaxHeight"])
    }

    @Test
    fun burningSubtitlesInUsesLongerSegments() = runTest {
        val parameters = transcodeParameters(Conversion(maxBitrate = 20_000_000, maxHeight = 1080), burnedSubtitleIndex = 3)

        assertEquals("3", parameters["SubtitleStreamIndex"])
        assertEquals("Encode", parameters["SubtitleMethod"])
        assertEquals("10", parameters["SegmentLength"])
    }

    @Test
    fun plainConversionKeepsTheServerSegmentLength() = runTest {
        val parameters = transcodeParameters(Conversion(maxBitrate = 4_000_000, maxHeight = 720))

        assertEquals(null, parameters["SegmentLength"])
    }

    private suspend fun transcodeParameters(conversion: Conversion, burnedSubtitleIndex: Int? = null): Parameters {
        val item = testEpisode("movie", number = null)
        val version = MediaVersion(VersionId("v"), name = null, container = "mkv", sizeBytes = null, bitrate = null, streams = emptyList())
        val request = TranscodeRequest("play", conversion, audioStreamIndex = 1, burnedSubtitleIndex = burnedSubtitleIndex)
        val endpoint = connector().transcodeEndpoint(session, item, version, request)
        return Url(endpoint.url).parameters
    }

    @Test
    fun trickplayImagesComeWhole() = runTest {
        assertContentEquals(ByteArray(300_000) { it.toByte() }, trickplay("small")?.bytes)
    }

    @Test
    fun oversizedTrickplayIsLeftOut() = runTest {
        assertNull(trickplay("oversized"))
    }

    private suspend fun trickplay(id: String): TrickplayImages.Bif? =
        connector().trickplayImages(session, testEpisode(id, number = 1), MediaVersion(VersionId("v"), null, "mkv", null, null, emptyList())) as TrickplayImages.Bif?

    private fun testEpisode(id: String, number: Int?) = MediaItem(
        id = ItemId(id),
        sourceId = session.sourceId,
        type = MediaItemType.Episode,
        title = id,
        year = null,
        overview = null,
        posterUrl = null,
        backdropUrl = null,
        userData = UserData(played = false, positionSeconds = 0.0),
        versions = emptyList(),
        episodeNumber = number,
        details = MediaDetails(seriesId = ItemId("show")),
    )

    @Test
    fun aNewBackdropMovesInFrontOfTheOldOnes() = runTest {
        connector().setArtwork(session, ItemId("backdrops"), ArtworkKind.Backdrop, ArtworkOption("https://art.example/new.jpg", "", "Fanart"))

        val changes = requests.filter { it.method != HttpMethod.Get }.map { it.url }
        assertEquals(listOf("/Items/backdrops/RemoteImages/Download", "/Items/backdrops/Images/Backdrop/2/Index"), changes.map { it.encodedPath })
        assertEquals("0", changes.last().parameters["NewIndex"])
    }

    private suspend fun probe(address: String) = withContext(Dispatchers.Default) { connector().probe(address) }

    private fun connector() = EmbyConnector(
        HttpClient(MockEngine { request -> requests += request; respondTo(request) }) {
            expectSuccess = true
            install(ContentNegotiation) { json(networkJson) }
        },
        ClientInfo("Arclight", "1", "Test", "en"),
    )

    private fun MockRequestHandleScope.respondTo(request: HttpRequestData) = when {
        request.url.host == "jellyfin.local" -> json("""{"Id":"jelly-id","ProductName":"Jellyfin Server"}""")
        request.url.encodedPath.endsWith("System/Info/Public") -> json("""{"Id":"emby-id","ServerName":"Home"}""")
        request.url.encodedPath.endsWith("small/index.bif") -> respond(ByteArray(300_000) { it.toByte() })
        request.url.encodedPath.endsWith("oversized/index.bif") -> respond(ByteArray(33 shl 20))
        request.url.encodedPath.endsWith("Playlists/list/Items") -> json(
            """{"Items":[{"Id":"e4","Type":"Episode","IndexNumber":4},{"Id":"avengers","Type":"Movie"}],"TotalRecordCount":2}""",
        )
        request.method == HttpMethod.Post && "/Items/backdrops/" in request.url.encodedPath -> respond("", HttpStatusCode.NoContent)
        request.url.encodedPath.endsWith("user/Items/backdrops") -> json(
            """{"Id":"backdrops","Type":"Movie","BackdropImageTags":[${if (requests.any { it.method == HttpMethod.Post }) "\"a\",\"b\",\"new\"" else "\"a\",\"b\""}]}""",
        )
        "/PlayedItems/" in request.url.encodedPath -> json("{}")
        request.url.encodedPath.endsWith("/Views") -> json(
            """{"Items":[{"Id":"movies","CollectionType":"movies","Name":"Movies"},{"Id":"lists","CollectionType":"playlists","Name":"Playlists"}],"TotalRecordCount":2}""",
        )
        request.url.parameters["MaxOfficialRating"] != null || request.url.encodedPath.endsWith("Resume") ->
            json("""{"Items":[],"TotalRecordCount":0}""")
        request.url.encodedPath.endsWith("Recommendations") && request.url.parameters["UserId"] == "user" -> json(
            """[{"RecommendationType":"SimilarToRecentlyPlayed","BaselineItemName":"Superman","Items":[{"Id":"similar","Type":"Movie"},{"Id":"seen","Type":"Movie","UserData":{"Played":true}}]}]""",
        )
        request.url.encodedPath.endsWith("user/Suggestions") -> json(
            """{"Items":[{"Id":"suggested","Type":"Movie"},{"Id":"seen","Type":"Movie","UserData":{"Played":true}}],"TotalRecordCount":2}""",
        )
        request.url.parameters["SortBy"] == "Random" -> json("""{"Items":[],"TotalRecordCount":0}""")
        request.url.encodedPath.endsWith("Suggestions") -> respondError(HttpStatusCode.NotFound)
        else -> respondToItems(request)
    }

    private fun MockRequestHandleScope.respondToItems(request: HttpRequestData) = when (request.url.parameters["ParentId"] ?: request.url.parameters["StartItemId"] ?: request.url.parameters["AdjacentTo"]) {
        "finale" -> json(
            """{"Items":[{"Id":"finale","Type":"Episode","IndexNumber":22},{"Id":"bloopers","Type":"Episode"},{"Id":"s2e1","Type":"Episode","IndexNumber":1}],"TotalRecordCount":3}""",
        )
        "s2e1" -> json(
            """{"Items":[{"Id":"finale","Type":"Episode","IndexNumber":22},{"Id":"s2e1","Type":"Episode","IndexNumber":1},{"Id":"s2e2","Type":"Episode","IndexNumber":2}],"TotalRecordCount":3}""",
        )
        "pilot" -> json(
            """{"Items":[{"Id":"pilot","Type":"Episode","IndexNumber":1},{"Id":"e2","Type":"Episode","IndexNumber":2}],"TotalRecordCount":2}""",
        )
        "movies" -> json(
            """{"Items":[{"Id":"bare","Type":"BoxSet","Name":"Bare"},{"Id":"art","Type":"BoxSet","Name":"Art","ImageTags":{"Primary":"t"}},{"Id":"broken","Type":"BoxSet","Name":"Broken","ImageTags":{"Primary":"broken"}}],"TotalRecordCount":3}""",
        )
        "bare", "art" -> json(
            """{"Items":[{"Id":"m1","Type":"Movie","ImageTags":{"Primary":"m1"}},{"Id":"m2","Type":"Movie","ImageTags":{"Primary":"m2"}}],"TotalRecordCount":2}""",
        )
        else -> respondError(HttpStatusCode.InternalServerError)
    }

    private fun MockRequestHandleScope.json(body: String) =
        respond(body, headers = headersOf(HttpHeaders.ContentType, "application/json"))

    private fun poster(id: String) = "http://emby.local/Items/$id/Images/Primary?tag=$id&maxHeight=900&quality=90"

    private val session = SourceSession(SourceId("s"), SourceKind.Emby, "Emby", "http://emby.local", "user", "token", "device")
}
