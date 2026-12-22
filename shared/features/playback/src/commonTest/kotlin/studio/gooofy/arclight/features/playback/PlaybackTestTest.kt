package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.VideoDecoderLimit
import studio.gooofy.arclight.core.testing.appleCapabilities
import studio.gooofy.arclight.features.playback.presentation.TestedFormat
import studio.gooofy.arclight.features.playback.presentation.playbackTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackTestTest {
    @Test
    fun unsupportedFormatsAreConverted() {
        assertEquals("Direct", format("Video", "H.264").result)
        assertEquals("Converted", format("Video", "AV1").result)
        assertEquals("Converted", format("Sound", "DTS").result)
    }

    @Test
    fun decoderLimitsAreShown() {
        val capabilities = appleCapabilities.copy(videoLimits = mapOf("hevc" to VideoDecoderLimit(3840, 2160, decodesTenBit = true)))

        assertEquals("Up to 4K, 10-bit", format("Video", "HEVC (H.265)", capabilities).detail)
    }

    @Test
    fun dolbyVisionFallsBackToHdr() {
        val capabilities = appleCapabilities.copy(dolbyVisionProfiles = emptySet(), convertsProfileSeven = false)

        assertEquals("Converted", format("Dolby Vision", "Profile 5", capabilities).result)
        assertEquals("Plays in HDR", format("Dolby Vision", "Profile 8", capabilities).detail)
    }

    @Test
    fun dolbyVisionNeedsATenBitDecoder() {
        val capabilities = appleCapabilities.copy(videoLimits = mapOf("hevc" to VideoDecoderLimit(3840, 2160, decodesTenBit = false)))

        assertEquals("Converted", format("Dolby Vision", "Profile 8", capabilities).result)
    }

    private fun format(group: String, name: String, capabilities: DeviceCapabilities = appleCapabilities): TestedFormat =
        playbackTest(capabilities).first { it.title == group }.formats.first { it.name == name }
}
