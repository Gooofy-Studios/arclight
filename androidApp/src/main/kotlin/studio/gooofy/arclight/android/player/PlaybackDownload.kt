package studio.gooofy.arclight.android.player

import android.content.Context
import androidx.media3.common.C
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

private const val MINIMUM_FREE_BYTES = 2L shl 30
private const val REQUEST_BYTES = 32L shl 20
private const val FRAGMENT_BYTES = 2L shl 20
private const val SECONDS_KEPT_BEHIND = 60

class PlaybackDownload(context: Context, private val url: String, upstream: DataSource.Factory, private val bufferSeconds: Int?) {
    private val root = File(context.cacheDir, "playback")
    private val directory = File(root, UUID.randomUUID().toString())
    private val database = StandaloneDatabaseProvider(context)
    private val cache: SimpleCache
    private val downloadSources: CacheDataSource.Factory
    private val playerSources: CacheDataSource.Factory
    private val executor = Executors.newSingleThreadExecutor()
    private val generation = AtomicInteger()
    @Volatile private var writer: CacheWriter? = null
    @Volatile private var isDownloading = false
    @Volatile private var isLowOnSpace = false
    @Volatile private var length: Long? = null
    @Volatile private var playerPosition = 0L

    val dataSourceFactory = DataSource.Factory { PlayerDataSource(playerSources.createDataSource()) }

    init {
        removeLeftovers()
        cache = SimpleCache(directory, NoOpCacheEvictor(), database)
        downloadSources = CacheDataSource.Factory()
            .setCache(cache)
            .setCacheWriteDataSinkFactory(CacheDataSink.Factory().setCache(cache).setFragmentSize(FRAGMENT_BYTES))
            .setUpstreamDataSourceFactory(upstream)
        playerSources = CacheDataSource.Factory()
            .setCache(cache)
            .setCacheWriteDataSinkFactory(null)
            .setUpstreamDataSourceFactory(upstream)
            .setFlags(CacheDataSource.FLAG_BLOCK_ON_CACHE or CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun resume(duration: Double) {
        if (isDownloading || isLowOnSpace || duration <= 0) return
        isDownloading = true
        val current = generation.get()
        executor.execute {
            if (bufferSeconds == null) downloadWhole(current) else downloadWindow(current, bufferSeconds, duration)
            isDownloading = false
        }
    }

    fun downloadedFraction(): Double? {
        val length = length ?: return null
        return downloadedEnd(playerPosition, length).toDouble() / length
    }

    fun close() {
        stopWriting()
        executor.execute {
            cache.release()
            SimpleCache.delete(directory, database)
        }
        executor.shutdown()
    }

    private fun downloadWindow(current: Int, seconds: Int, duration: Double) {
        val length = length ?: return
        val bytesPerSecond = length / duration
        while (!isLowOnSpace && generation.get() == current) {
            val end = (playerPosition + seconds * bytesPerSecond).toLong().roundedUpToFragment().coerceAtMost(length)
            removeOutside((playerPosition - SECONDS_KEPT_BEHIND * bytesPerSecond).toLong()..end)
            val request = nextRequest(playerPosition, end) ?: return
            if (!write(request, current)) return
        }
    }

    private fun Long.roundedUpToFragment(): Long = (this + FRAGMENT_BYTES - 1) / FRAGMENT_BYTES * FRAGMENT_BYTES

    private fun removeOutside(kept: LongRange) {
        cache.getCachedSpans(url)
            .filter { it.position + it.length <= kept.first || it.position >= kept.last }
            .forEach(cache::removeSpan)
    }

    private fun downloadWhole(current: Int) {
        val length = length ?: return
        while (!isLowOnSpace && generation.get() == current) {
            val request = nextRequest(playerPosition, length) ?: nextRequest(0, length) ?: return
            if (!write(request, current)) return
        }
    }

    private fun nextRequest(from: Long, end: Long): DataSpec? {
        val start = downloadedEnd(from, end)
        if (start >= end) return null
        val missing = -cache.getCachedLength(url, start, end - start)
        return DataSpec.Builder()
            .setUri(url)
            .setPosition(start)
            .setLength(missing.coerceAtMost(REQUEST_BYTES))
            .setFlags(DataSpec.FLAG_ALLOW_CACHE_FRAGMENTATION)
            .build()
    }

    private fun downloadedEnd(from: Long, length: Long): Long =
        from + cache.getCachedLength(url, from, length - from).coerceAtLeast(0)

    private fun write(request: DataSpec, current: Int): Boolean {
        val next = CacheWriter(downloadSources.createDataSourceForDownloading(), request, null) { _, _, _ ->
            if (directory.usableSpace < MINIMUM_FREE_BYTES) stopForLowSpace()
        }
        writer = next
        if (generation.get() != current) return false
        return try {
            next.cache()
            true
        } catch (_: IOException) {
            false
        }
    }

    private fun stopForLowSpace() {
        isLowOnSpace = true
        writer?.cancel()
    }

    private fun stopWriting() {
        generation.incrementAndGet()
        writer?.cancel()
    }

    private fun removeLeftovers() {
        root.listFiles()?.filterNot(SimpleCache::isCacheFolderLocked)?.forEach { SimpleCache.delete(it, database) }
    }

    private inner class PlayerDataSource(private val source: DataSource) : DataSource by source {
        override fun open(dataSpec: DataSpec): Long {
            playerPosition = dataSpec.position
            stopWriting()
            val remaining = source.open(dataSpec)
            if (remaining != C.LENGTH_UNSET.toLong()) length = dataSpec.position + remaining
            return remaining
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            val count = source.read(buffer, offset, length)
            if (count > 0) playerPosition += count
            return count
        }

        override fun getResponseHeaders(): Map<String, List<String>> = source.responseHeaders
    }
}
