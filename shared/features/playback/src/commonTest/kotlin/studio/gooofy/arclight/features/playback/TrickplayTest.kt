package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.SheetLayout
import studio.gooofy.arclight.core.model.TrickplayImages
import studio.gooofy.arclight.features.playback.domain.FrameCrop
import studio.gooofy.arclight.features.playback.domain.Trickplay
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TrickplayTest {
    private val frames = listOf(byteArrayOf(1, 2), byteArrayOf(3), byteArrayOf(4, 5, 6))

    @Test
    fun readsFramesFromTheIndex() {
        val trickplay = Trickplay.parse(TrickplayImages.Bif(bif(frames)))!!

        assertEquals(3, trickplay.frameCount)
        assertContentEquals(byteArrayOf(4, 5, 6), trickplay.image(2))
    }

    @Test
    fun picksTheFrameCoveringAPosition() {
        val trickplay = Trickplay.parse(TrickplayImages.Bif(bif(frames, intervalMs = 10_000)))!!

        assertEquals(0, trickplay.frameIndexAt(9.9))
        assertEquals(1, trickplay.frameIndexAt(10.0))
        assertEquals(2, trickplay.frameIndexAt(500.0))
    }

    @Test
    fun emptyFileHasNoTrickplay() {
        assertNull(Trickplay.parse(TrickplayImages.Bif(bif(emptyList()))))
    }

    @Test
    fun otherFormatsHaveNoTrickplay() {
        assertNull(Trickplay.parse(TrickplayImages.Bif(ByteArray(128))))
    }

    @Test
    fun sheetsAreCutIntoFrames() {
        val layout = SheetLayout(columns = 2, rows = 2, frameWidth = 320, frameHeight = 180, frameCount = 6, intervalSeconds = 10.0)
        val trickplay = Trickplay.parse(TrickplayImages.Sheets(listOf(byteArrayOf(1), byteArrayOf(2)), layout))!!

        assertEquals(FrameCrop(320, 180, 320, 180), trickplay.frameAt(35.0).crop)
        assertEquals(1, trickplay.frameAt(55.0).imageIndex)
        assertEquals(FrameCrop(320, 0, 320, 180), trickplay.frameAt(55.0).crop)
        assertContentEquals(byteArrayOf(2), trickplay.image(1))
    }

    @Test
    fun missingSheetsHaveNoTrickplay() {
        val layout = SheetLayout(columns = 2, rows = 2, frameWidth = 320, frameHeight = 180, frameCount = 6, intervalSeconds = 10.0)

        assertNull(Trickplay.parse(TrickplayImages.Sheets(listOf(byteArrayOf(1)), layout)))
    }

    @Test
    fun truncatedFileHasNoTrickplay() {
        assertNull(Trickplay.parse(TrickplayImages.Bif(bif(frames).copyOf(100))))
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
