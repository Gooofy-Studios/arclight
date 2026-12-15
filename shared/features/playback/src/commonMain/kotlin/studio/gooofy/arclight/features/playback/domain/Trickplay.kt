package studio.gooofy.arclight.features.playback.domain

class Trickplay private constructor(
    private val bytes: ByteArray,
    private val frames: List<Frame>,
) {
    val frameCount: Int get() = frames.size

    fun frameIndexAt(seconds: Double): Int =
        frames.indexOfLast { it.startSeconds <= seconds }.coerceAtLeast(0)

    fun frame(index: Int): ByteArray = frames[index].let { bytes.copyOfRange(it.start, it.end) }

    private class Frame(val startSeconds: Double, val start: Int, val end: Int)

    companion object {
        fun parse(bytes: ByteArray): Trickplay? {
            if (bytes.size < INDEX_OFFSET || !bytes.copyOf(MAGIC.size).contentEquals(MAGIC)) return null
            val count = bytes.uintAt(COUNT_OFFSET).toInt()
            val intervalSeconds = (bytes.uintAt(INTERVAL_OFFSET).takeIf { it > 0 } ?: DEFAULT_INTERVAL_MS) / MS_PER_SECOND
            if (count == 0 || bytes.size < INDEX_OFFSET + (count + 1) * ENTRY_SIZE) return null
            val frames = (0 until count).map { index ->
                val entry = INDEX_OFFSET + index * ENTRY_SIZE
                Frame(
                    startSeconds = bytes.uintAt(entry) * intervalSeconds,
                    start = bytes.uintAt(entry + Int.SIZE_BYTES).toInt(),
                    end = bytes.uintAt(entry + ENTRY_SIZE + Int.SIZE_BYTES).toInt(),
                )
            }
            return Trickplay(bytes, frames).takeIf { frames.all { it.start in 0..it.end && it.end <= bytes.size } }
        }
    }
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
