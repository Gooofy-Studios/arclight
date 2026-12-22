package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.SheetLayout
import studio.gooofy.arclight.core.model.TrickplayImages

class Trickplay private constructor(
    private val frames: List<TrickplayFrame>,
    private val readImage: (index: Int) -> ByteArray?,
) {
    val frameCount: Int get() = frames.size

    fun frameIndexAt(seconds: Double): Int =
        frames.indexOfLast { it.startSeconds <= seconds }.coerceAtLeast(0)

    fun frameAt(seconds: Double): TrickplayFrame = frames[frameIndexAt(seconds)]

    fun image(index: Int): ByteArray? = readImage(index)

    companion object {
        fun parse(images: TrickplayImages): Trickplay? = when (images) {
            is TrickplayImages.Bif -> parseBif(images.bytes)
            is TrickplayImages.Sheets -> ofSheets(images)
        }

        private fun ofSheets(images: TrickplayImages.Sheets): Trickplay? {
            val layout = images.layout
            if (layout.frameCount == 0 || images.sheets.size < layout.sheetCount) return null
            return Trickplay((0 until layout.frameCount).map(layout::frame), images.sheets::get)
        }

        private fun parseBif(bytes: ByteArray): Trickplay? {
            if (bytes.size < INDEX_OFFSET || !bytes.copyOf(MAGIC.size).contentEquals(MAGIC)) return null
            val count = bytes.uintAt(COUNT_OFFSET).toInt()
            val intervalSeconds = (bytes.uintAt(INTERVAL_OFFSET).takeIf { it > 0 } ?: DEFAULT_INTERVAL_MS) / MS_PER_SECOND
            if (count == 0 || bytes.size < INDEX_OFFSET + (count + 1) * ENTRY_SIZE) return null
            val frames = (0 until count).map { index ->
                val entry = INDEX_OFFSET + index * ENTRY_SIZE
                BifFrame(
                    startSeconds = bytes.uintAt(entry) * intervalSeconds,
                    start = bytes.uintAt(entry + Int.SIZE_BYTES).toInt(),
                    end = bytes.uintAt(entry + ENTRY_SIZE + Int.SIZE_BYTES).toInt(),
                )
            }
            if (frames.any { it.start !in 0..it.end || it.end > bytes.size }) return null
            return Trickplay(frames.mapIndexed { index, frame -> TrickplayFrame(frame.startSeconds, index) }) { index ->
                frames[index].let { bytes.copyOfRange(it.start, it.end) }
            }
        }
    }
}

data class TrickplayFrame(val startSeconds: Double, val imageIndex: Int, val crop: FrameCrop? = null)

data class FrameCrop(val x: Int, val y: Int, val width: Int, val height: Int)

private class BifFrame(val startSeconds: Double, val start: Int, val end: Int)

private fun SheetLayout.frame(index: Int): TrickplayFrame {
    val position = index % framesPerSheet
    return TrickplayFrame(
        startSeconds = index * intervalSeconds,
        imageIndex = index / framesPerSheet,
        crop = FrameCrop(position % columns * frameWidth, position / columns * frameHeight, frameWidth, frameHeight),
    )
}

private fun ByteArray.uintAt(offset: Int): Long =
    (0 until Int.SIZE_BYTES).fold(0L) { value, byte -> value or ((this[offset + byte].toLong() and BYTE_MASK) shl (byte * Byte.SIZE_BITS)) }

private val MAGIC = byteArrayOf(0x89.toByte(), 0x42, 0x49, 0x46, 0x0d, 0x0a, 0x1a, 0x0a)
private const val COUNT_OFFSET = 12
private const val INTERVAL_OFFSET = 16
private const val INDEX_OFFSET = 64
private const val ENTRY_SIZE = 8
private const val DEFAULT_INTERVAL_MS = 1000L
private const val MS_PER_SECOND = 1000.0
private const val BYTE_MASK = 0xFFL
