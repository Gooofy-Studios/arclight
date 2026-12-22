package studio.gooofy.arclight.sources.jellyfin

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import studio.gooofy.arclight.core.model.ContentRating
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

internal class RecentTitles(private val timeSource: TimeSource = TimeSource.Monotonic) {
    private val mutex = Mutex()
    private val loaded = mutableMapOf<Key, Loaded>()

    suspend fun of(session: SourceSession, load: suspend () -> List<MediaItem>): List<MediaItem> = mutex.withLock {
        val key = Key(session.sourceId, session.maxRating)
        loaded[key]?.takeIf { it.at.elapsedNow() < EXPIRY }?.let { return it.titles }
        load().also { loaded[key] = Loaded(it, timeSource.markNow()) }
    }

    private data class Key(val sourceId: SourceId, val maxRating: ContentRating?)

    private class Loaded(val titles: List<MediaItem>, val at: TimeMark)

    private companion object {
        val EXPIRY = 5.minutes
    }
}
