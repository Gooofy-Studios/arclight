package studio.gooofy.arclight.sources.embycommon

import studio.gooofy.arclight.core.model.DvProfile
import studio.gooofy.arclight.core.model.HdrFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EmbyMappingTest {
    @Test
    fun embyDolbyVisionSubTypeMapsToProfileAndCompatibility() {
        val stream = MediaStreamDto(index = 0, type = "Video", codec = "HEVC", extendedVideoSubType = "DoviProfile81").toMediaStream()!!

        assertEquals(DvProfile(8, null, 1), stream.dvProfile)
        assertEquals(HdrFormat.DolbyVision, stream.hdrFormat)
        assertEquals("hevc", stream.codec)
    }

    @Test
    fun atmosIsDetectedFromDisplayTitle() {
        val stream = MediaStreamDto(index = 1, type = "Audio", codec = "eac3", displayTitle = "English Dolby Digital+ Atmos 5.1").toMediaStream()!!

        assertTrue(stream.isAtmos)
    }

    @Test
    fun baseUrlGetsSchemeAndLosesTrailingSlash() {
        assertEquals("http://192.168.1.10:8096", normalizeBaseUrl(" 192.168.1.10:8096/ "))
        assertEquals("https://emby.example.com", normalizeBaseUrl("https://emby.example.com/"))
    }
}
