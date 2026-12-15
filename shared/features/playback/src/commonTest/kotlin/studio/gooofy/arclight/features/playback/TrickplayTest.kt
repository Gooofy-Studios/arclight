package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.features.playback.domain.Trickplay
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TrickplayTest {
    private val frames = listOf(byteArrayOf(1, 2), byteArrayOf(3), byteArrayOf(4, 5, 6))

    @Test
    fun readsFramesFromTheIndex() {
        val trickplay = Trickplay.parse(bif(frames))!!

        assertEquals(3, trickplay.frameCount)
        assertContentEquals(byteArrayOf(4, 5, 6), trickplay.frame(2))
    }

    @Test
    fun picksTheFrameCoveringAPosition() {
        val trickplay = Trickplay.parse(bif(frames, intervalMs = 10_000))!!

        assertEquals(0, trickplay.frameIndexAt(9.9))
        assertEquals(1, trickplay.frameIndexAt(10.0))
        assertEquals(2, trickplay.frameIndexAt(500.0))
    }

    @Test
    fun emptyFileHasNoTrickplay() {
        assertNull(Trickplay.parse(bif(emptyList())))
    }

    @Test
    fun otherFormatsHaveNoTrickplay() {
        assertNull(Trickplay.parse(ByteArray(128)))
    }

    @Test
    fun truncatedFileHasNoTrickplay() {
        assertNull(Trickplay.parse(bif(frames).copyOf(100)))
    }
}

internal fun bif(frames: List<ByteArray>, intervalMs: Int = 1000): ByteArray {
    val headerSize = 64 + (frames.size + 1) * 8
    val offsets = frames.runningFold(headerSize) { offset, frame -> offset + frame.size }
    val header = ByteArray(headerSize).apply {
        byteArrayOf(0x89.toByte(), 0x42, 0x49, 0x46, 0x0d, 0x0a, 0x1a, 0x0a).copyInto(this)
        putUInt(12, frames.size)
        putUInt(16, intervalMs)
        offsets.forEachIndexed { index, offset ->
            putUInt(64 + index * 8, if (index == frames.size) -1 else index)
            putUInt(68 + index * 8, offset)
        }
    }
    return frames.fold(header) { bytes, frame -> bytes + frame }
}

private fun ByteArray.putUInt(offset: Int, value: Int) {
    repeat(4) { this[offset + it] = (value shr (it * 8)).toByte() }
}
