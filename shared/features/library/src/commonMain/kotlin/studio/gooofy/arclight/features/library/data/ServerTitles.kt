package studio.gooofy.arclight.features.library.data

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.providerKeys
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SourceAccess

internal class ServerTitles(
    private val sources: SourceAccess,
    private val sessionStore: SessionStore,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val mutex = Mutex()
    private val loads = mutableMapOf<SourceId, Load>()
    private val _lateArrivals = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    val lateArrivals: SharedFlow<Unit> = _lateArrivals.asSharedFlow()

    suspend fun on(sourceId: SourceId): TitleIndex? {
        val session = sessionStore.sessions.value.firstOrNull { it.sourceId == sourceId } ?: return null
        val load = mutex.withLock {
            loads[sourceId]?.takeIf { it.isUsableFor(session) } ?: startLoad(session).also { loads[sourceId] = it }
        }
        return if (load.index.isCompleted) load.index.await() else withTimeoutOrNull(LOAD_WAIT - load.age) { load.index.await() }
    }

    suspend fun forget(sourceIds: Set<SourceId>) = mutex.withLock { loads -= sourceIds }

    private fun startLoad(session: SourceSession): Load {
        val started = TimeSource.Monotonic.markNow()
        val index = scope.async {
            val loaded = titleIndex(session.sourceId)
            if (loaded != null && started.elapsedNow() > LOAD_WAIT) _lateArrivals.tryEmit(Unit)
            loaded
        }
        return Load(session, index, started)
    }

    private suspend fun titleIndex(sourceId: SourceId): TitleIndex? = try {
        TitleIndex(sources.withSource(sourceId) { titles(it) })
    } catch (_: AppException) {
        null
    }

    private class Load(private val session: SourceSession, val index: Deferred<TitleIndex?>, private val started: TimeSource.Monotonic.ValueTimeMark) {
        val age: Duration get() = started.elapsedNow()

        fun isUsableFor(current: SourceSession): Boolean = session == current && (!index.isCompleted || age < maxAge)

        @OptIn(ExperimentalCoroutinesApi::class)
        private val maxAge: Duration get() = if (index.getCompleted() == null) RETRY_AFTER else MAX_AGE
    }

    private companion object {
        val LOAD_WAIT = 3.seconds
        val RETRY_AFTER = 10.seconds
        val MAX_AGE = 1.hours
    }
}

internal class TitleIndex(titles: List<MediaItem>) {
    private val byKey = titles.flatMap { title -> providerKeys(title.type, title.providerIds).map { it to title } }.toMap()
    private val providerIds = titles.associate { it.id to it.providerIds }

    fun find(type: MediaItemType, providerIds: Map<String, String>): MediaItem? = providerKeys(type, providerIds).firstNotNullOfOrNull(byKey::get)

    fun providerIdsOf(id: ItemId): Map<String, String> = providerIds[id].orEmpty()
}
