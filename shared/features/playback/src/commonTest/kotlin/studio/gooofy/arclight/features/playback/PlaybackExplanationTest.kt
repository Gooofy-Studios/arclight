package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.DvProfile
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.player.PlaybackStream
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.testing.appleCapabilities
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testStream
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.presentation.playbackExplanation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaybackExplanationTest {
    @Test
    fun directPlayNeedsNoReasons() {
        val explanation = playbackExplanation(plan(dv = DvProfile(8, 6, 1)))

        assertEquals("Plays directly in Dolby Vision", explanation.headline)
        assertTrue(explanation.reasons.isEmpty())
    }

    @Test
    fun remuxSaysWhyAndKeepsTheVideo() {
        val explanation = playbackExplanation(plan(audioCodec = "truehd"))

        assertEquals("Repackaged by the server", explanation.headline)
        assertEquals(
            listOf(
                "This device can't play TRUEHD audio.",
                "The server keeps the original video and converts the audio to stereo AAC.",
            ),
            explanation.reasons,
        )
    }

    @Test
    fun aLowerQualityConvertsEverything() {
        val plan = plan(audioCodec = "truehd")

        val explanation = playbackExplanation(plan, stream(LOW))

        assertEquals("Converted by the server", explanation.headline)
        assertEquals("The server converts the video to H.264 at up to 720p and the audio to stereo AAC.", explanation.reasons.last())
    }

    @Test
    fun aContainerOnlyProblemIsRepackagedWithoutConverting() {
        val explanation = playbackExplanation(plan(container = "avi"))

        assertEquals("The server repackages the file without converting it.", explanation.reasons.last())
    }

    @Test
    fun aChosenQualityReplacesTheDirectPlayReasons() {
        val plan = plan(dv = DvProfile(7, 6, 6))

        val explanation = playbackExplanation(plan, stream(LOW))

        assertEquals(
            listOf(
                "You chose 720p · 4 Mbps instead of the original file.",
                "The server converts the video to H.264 at up to 720p and the audio to stereo AAC.",
            ),
            explanation.reasons,
        )
    }

    @Test
    fun burnedSubtitlesAreMentioned() {
        val plan = plan(extraStreams = listOf(testStream(2, StreamType.Subtitle, "pgssub")))

        val explanation = playbackExplanation(plan, stream(LOW, burnedSubtitleIndex = 2))

        assertTrue(explanation.reasons.last().endsWith("subtitles are burned into the video."))
    }

    private fun stream(quality: QualityOption, burnedSubtitleIndex: Int? = null) =
        PlaybackStream(StreamEndpoint("http://stream", emptyMap()), quality, 0.0, audioStreamIndex = 1, burnedSubtitleIndex = burnedSubtitleIndex)

    private fun plan(dv: DvProfile? = null, audioCodec: String = "eac3", container: String = "mkv", extraStreams: List<MediaStream> = emptyList()) =
        PlaybackPlanner().plan(
            testItem(),
            testVersion(container = container, streams = listOf(testStream(0, StreamType.Video, "hevc", dv), testStream(1, StreamType.Audio, audioCodec)) + extraStreams),
            emptyMap(),
            appleCapabilities,
        )

    private companion object {
        val LOW = QualityOption("720p · 4 Mbps", maxBitrate = 4_000_000, maxHeight = 720)
    }
}
