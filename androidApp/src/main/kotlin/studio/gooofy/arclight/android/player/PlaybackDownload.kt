package studio.gooofy.arclight.android.player

import android.content.Context
import androidx.media3.common.C
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.CacheSpan
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.SimpleCache
import java.io.File
import java.io.IOException
import java.util.TreeSet
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

private const val MINIMUM_FREE_BYTES = 2L shl 30
private const val LENGTH_POLL_MILLIS = 250L
private const val LENGTH_POLL_ATTEMPTS = 120

class PlaybackDownload(context: Context, private val url: String, upstream: DataSource.Factory) {
    private val root = File(context.cacheDir, "playback")
    private val directory = File(root, UUID.randomUUID().toString())
    private val database = StandaloneDatabaseProvider(context)
    private val cache: SimpleCache
    private val executor = Executors.newSingleThreadExecutor()
    private val generation = AtomicInteger()
    @Volatile private var writer: CacheWriter? = null
    @Volatile private var isLowOnSpace = false

    val dataSourceFactory: CacheDataSource.Factory

    init {
        removeLeftovers()
        cache = SimpleCache(directory, FreeSpaceEvictor(directory), database)
        dataSourceFactory = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstream)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun downloadFrom(fraction: Double) {
        val current = generation.incrementAndGet()
        writer?.cancel()
        executor.execute { if (!isLowOnSpace) download(current, fraction) }
    }

    fun downloadedFraction(fromFraction: Double): Double? {
        val length = contentLength() ?: return null
        val start = (length * fromFraction).toLong()
        val downloaded = cache.getCachedLength(url, start, length - start).coerceAtLeast(0)
        return (start + downloaded).toDouble() / length
    }

    fun close() {
        generation.incrementAndGet()
        writer?.cancel()
        executor.execute {
            cache.release()
            SimpleCache.delete(directory, database)
        }
        executor.shutdown()
    }

    private fun download(current: Int, fraction: Double) {
        val length = awaitContentLength(current) ?: return
        if (write((length * fraction).toLong(), current)) write(0, current)
    }

    private fun write(position: Long, current: Int): Boolean {
        val spec = DataSpec.Builder().setUri(url).setPosition(position).build()
        val next = CacheWriter(dataSourceFactory.createDataSourceForDownloading(), spec, null) { _, _, _ ->
            if (directory.usableSpace < MINIMUM_FREE_BYTES) stopForLowSpace()
        }
        writer = next
        if (generation.get() != current) return false
        return try {
            next.cache()
            true
        } catch (_: IOException) {
            if (generation.get() == current) isLowOnSpace = true
            false
        }
    }

    private fun stopForLowSpace() {
        isLowOnSpace = true
        writer?.cancel()
    }

    private fun awaitContentLength(current: Int): Long? {
        repeat(LENGTH_POLL_ATTEMPTS) {
            if (generation.get() != current) return null
            contentLength()?.let { return it }
            Thread.sleep(LENGTH_POLL_MILLIS)
        }
        return null
    }

    private fun contentLength(): Long? =
        ContentMetadata.getContentLength(cache.getContentMetadata(url)).takeIf { it != C.LENGTH_UNSET.toLong() && it > 0 }

    private fun removeLeftovers() {
        root.listFiles()?.filterNot(SimpleCache::isCacheFolderLocked)?.forEach { SimpleCache.delete(it, database) }
    }
}

private class FreeSpaceEvictor(private val directory: File) : CacheEvictor {
    private val spans = TreeSet(compareBy<CacheSpan>({ it.lastTouchTimestamp }, { it.position }))

    override fun requiresCacheSpanTouches() = true

    override fun onCacheInitialized() = Unit

    override fun onStartFile(cache: Cache, key: String, position: Long, length: Long) {
        while (spans.size > 1 && directory.usableSpace < MINIMUM_FREE_BYTES) cache.removeSpan(spans.first())
    }

    override fun onSpanAdded(cache: Cache, span: CacheSpan) {
        spans.add(span)
    }

    override fun onSpanRemoved(cache: Cache, span: CacheSpan) {
        spans.remove(span)
    }

    override fun onSpanTouched(cache: Cache, oldSpan: CacheSpan, newSpan: CacheSpan) {
        onSpanRemoved(cache, oldSpan)
        onSpanAdded(cache, newSpan)
    }
}
