package studio.gooofy.arclight.sources.embycommon

import studio.gooofy.arclight.core.model.DvProfile
import studio.gooofy.arclight.core.model.HdrFormat
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

private val testSession = SourceSession(SourceId("s"), SourceKind.Emby, "Emby", "http://emby.local", "user", "token", "device")

class EmbyMappingTest {
    @Test
    fun embyDolbyVisionSubTypeMapsToProfileAndCompatibility() {
        val stream = MediaStreamDto(index = 0, type = "Video", codec = "HEVC", extendedVideoSubType = "DoviProfile81").toMediaStream()!!

        assertEquals(DvProfile(8, null, 1), stream.dvProfile)
        assertEquals(HdrFormat.DolbyVision, stream.hdrFormat)
        assertEquals("hevc", stream.codec)
    }

    @Test
    fun videoSizeAndBitDepthAreMapped() {
        val stream = MediaStreamDto(index = 0, type = "Video", codec = "hevc", width = 3840, height = 1606, bitDepth = 10).toMediaStream()!!

        assertEquals(listOf(3840, 1606, 10), listOf(stream.width, stream.height, stream.bitDepth))
    }

    @Test
    fun atmosIsDetectedFromDisplayTitle() {
        val stream = MediaStreamDto(index = 1, type = "Audio", codec = "eac3", displayTitle = "English Dolby Digital+ Atmos 5.1").toMediaStream()!!

        assertTrue(stream.isAtmos)
    }

    @Test
    fun episodeKeepsSeriesNumbersRuntimeAndStill() {
        val item = BaseItemDto(
            id = "ep",
            name = "Woe's Hollow",
            type = "Episode",
            imageTags = mapOf("Primary" to "still"),
            seriesName = "Severance",
            parentIndexNumber = 2,
            indexNumber = 4,
            runTimeTicks = 25_800_000_000,
            dateCreated = "2026-12-01T18:30:00.0000000Z",
            userData = UserDataDto(playbackPositionTicks = 12_000_000_000, lastPlayedDate = "2026-12-10T21:00:00.0000000Z"),
        ).toMediaItem(testSession)

        assertEquals("Severance", item.seriesName)
        assertEquals(2 to 4, item.seasonNumber to item.episodeNumber)
        assertEquals(2_580.0, item.runtimeSeconds)
        assertEquals(Instant.parse("2026-12-01T18:30:00Z"), item.addedAt)
        assertEquals(Instant.parse("2026-12-10T21:00:00Z"), item.userData.lastPlayedAt)
        assertEquals("http://emby.local/Items/ep/Images/Primary?tag=still&maxWidth=1280&quality=90", item.thumbUrl)
    }

    @Test
    fun movieThumbFallsBackToParentBackdrop() {
        val item = BaseItemDto(id = "m", type = "Movie", parentBackdropItemId = "series", parentBackdropImageTags = listOf("bd"))
            .toMediaItem(testSession)

        assertEquals("http://emby.local/Items/series/Images/Backdrop?tag=bd&maxWidth=1280&quality=90", item.thumbUrl)
    }

    @Test
    fun baseUrlGetsSchemeAndLosesTrailingSlash() {
        assertEquals("http://192.168.1.10:8096", normalizeBaseUrl(" 192.168.1.10:8096/ "))
        assertEquals("https://emby.example.com", normalizeBaseUrl("https://emby.example.com/"))
    }
}
