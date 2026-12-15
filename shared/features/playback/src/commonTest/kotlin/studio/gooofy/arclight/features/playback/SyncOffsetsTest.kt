package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.features.playback.domain.SyncOffsets
import studio.gooofy.arclight.features.playback.domain.SyncTarget
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncOffsetsTest {
    @Test
    fun adjustsInTenthsOfASecond() {
        val offsets = SyncOffsets().adjusted(SyncTarget.Subtitles, 3).adjusted(SyncTarget.Subtitles, 1)

        assertEquals(0.4, offsets.subtitleSeconds)
        assertEquals(0.0, offsets.audioSeconds)
    }

    @Test
    fun staysWithinTenSeconds() {
        val offsets = SyncOffsets().adjusted(SyncTarget.Audio, -500)

        assertEquals(-10.0, offsets.audioSeconds)
    }

    @Test
    fun aNewFileKeepsOnlyTheAudioOffset() {
        val offsets = SyncOffsets(subtitleSeconds = 1.5, audioSeconds = -0.2).forNewFile()

        assertEquals(SyncOffsets(audioSeconds = -0.2), offsets)
    }

    @Test
    fun labelsShowTheSign() {
        assertEquals(listOf("+0.3 s", "-1.2 s", "0.0 s"), listOf(0.3, -1.2, 0.0).map(SyncOffsets::label))
    }
}
