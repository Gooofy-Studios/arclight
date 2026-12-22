package studio.gooofy.arclight.features.trakt.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.player.WatchHistory
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.features.trakt.domain.QueuedChange
import studio.gooofy.arclight.features.trakt.domain.TraktEngine
import studio.gooofy.arclight.features.trakt.domain.TraktError
import studio.gooofy.arclight.features.trakt.domain.TraktException
import studio.gooofy.arclight.features.trakt.domain.TraktStatus
import studio.gooofy.arclight.features.trakt.domain.WatchChange
import studio.gooofy.arclight.features.trakt.domain.adding
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class DefaultTraktEngine(
    private val pro: ProAccess,
    private val accounts: TraktAccounts,
    private val states: TraktStateStore,
    private val sync: TraktSync,
    private val sessions: SessionStore,
    private val lists: TraktLists,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val now: () -> Instant = Clock.System::now,
) : TraktEngine, WatchHistory {
    private val _status = MutableStateFlow(TraktStatus.Idle)
    private val _imports = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val wakes = Channel<Unit>(Channel.CONFLATED)
    private var active: ActiveConnection? = null
    private var comparesAll = false

    override val status: StateFlow<TraktStatus> = _status.asStateFlow()
    override val waiting: StateFlow<Int> = states.waiting
    override val imports: Flow<Unit> = _imports.asSharedFlow()

    override fun start() {
        scope.launch {
            combine(accounts.active, pro.isPro) { active, isPro -> active.takeIf { isPro } }
                .distinctUntilChanged { old, new -> old?.key == new?.key }
                .collectLatest { connected ->
                    active = connected
                    lists.show(connected)
                    _status.value = if (connected?.needsReconnect == true) TraktStatus.SignedOut else TraktStatus.Idle
                    if (connected != null && !connected.needsReconnect) keepInStep(connected)
                }
        }
        scope.launch { sessions.sessions.collect { wake() } }
    }

    override fun resume() = wake()

    override fun syncNow() {
        comparesAll = true
        wake()
    }

    override fun finished(item: MediaItem) = record(listOf(item), WatchChange.Finished)

    override fun marked(items: List<MediaItem>, played: Boolean) =
        record(items, if (played) WatchChange.MarkedWatched else WatchChange.MarkedUnwatched)

    private fun wake() {
        wakes.trySend(Unit)
    }

    private suspend fun keepInStep(connected: ActiveConnection) {
        var failures = 0
        comparesAll = false
        wake()
        wakes.receive()
        while (true) {
            val retry = update(connected, failures)
            failures = if (retry == null) 0 else failures + 1
            when {
                retry == null -> wakes.receive()
                _status.value == TraktStatus.Busy -> delay(retry)
                else -> withTimeoutOrNull(retry) { wakes.receive() }
            }
        }
    }

    private suspend fun update(connected: ActiveConnection, failures: Int): Duration? {
        _status.value = TraktStatus.Syncing
        return try {
            val outcome = sync.run(connected.profileId, connected.connection, comparesAll)
            lists.noteActivity(outcome.activities.lists)
            if (outcome.imported > 0) _imports.emit(Unit)
            if (outcome.isComplete) comparesAll = false
            _status.value = if (outcome.isComplete) TraktStatus.Idle else TraktStatus.ServersOffline
            backoff(failures).takeUnless { outcome.isComplete }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TraktException) {
            _status.value = e.error.status
            e.error.retryAfter(failures)
        } catch (_: Exception) {
            _status.value = TraktStatus.Failed
            backoff(failures)
        }
    }

    private fun TraktError.retryAfter(failures: Int): Duration? = when (this) {
        is TraktError.Busy -> retryAfter?.plus(1.seconds) ?: backoff(failures)
        TraktError.Offline, TraktError.Unknown, TraktError.Rejected -> backoff(failures)
        TraktError.SignedOut, TraktError.InvalidGrant, TraktError.LimitReached -> null
    }

    private fun backoff(failures: Int): Duration =
        FIRST_RETRY * (1 shl failures.coerceAtMost(MAX_DOUBLINGS)) * Random.nextDouble(JITTER_FROM, JITTER_TO)

    private fun record(items: List<MediaItem>, change: WatchChange) {
        val connected = active ?: return
        val options = accounts.options(connected.profileId)
        if (change != WatchChange.MarkedUnwatched && !options.sends(change)) return
        val known = sessions.sessions.value.mapTo(mutableSetOf()) { it.sourceId }
        val changes = items.filter { it.sourceId in known && it.type in WATCHED_TYPES }.map { it.toChange(change) }
        if (changes.isEmpty()) return
        scope.launch {
            if (options.sends(change)) enqueue(connected, changes)
            val resolved = changes.map { sync.resolve(it) }
            if (change == WatchChange.MarkedUnwatched) accounts.noteUnwatched(connected.profileId, resolved.flatMapTo(mutableSetOf()) { it.keys }, now())
            replace(connected, changes.zip(resolved).toMap())
            wake()
        }
    }

    private suspend fun enqueue(connected: ActiveConnection, changes: List<QueuedChange>) =
        states.update(connected.profileId, connected.connection.id) { state -> state.copy(queue = changes.fold(state.queue) { queue, change -> queue.adding(change) }) }

    private suspend fun replace(connected: ActiveConnection, resolved: Map<QueuedChange, QueuedChange>) =
        states.update(connected.profileId, connected.connection.id) { state -> state.copy(queue = state.queue.map { resolved[it] ?: it }) }

    private fun MediaItem.toChange(change: WatchChange) = QueuedChange(
        change = change,
        at = now(),
        sourceId = sourceId.value,
        itemId = id.value,
        type = type,
        providerIds = providerIds.takeIf { type != MediaItemType.Episode },
        seriesId = details.seriesId?.value,
        season = seasonNumber,
        episode = episodeNumber,
    )

    private val ActiveConnection.key: Any get() = Triple(profileId, connection.id, needsReconnect)

    private companion object {
        val WATCHED_TYPES = setOf(MediaItemType.Movie, MediaItemType.Episode, MediaItemType.Series)
        val FIRST_RETRY = 1.minutes
        const val MAX_DOUBLINGS = 5
        const val JITTER_FROM = 0.8
        const val JITTER_TO = 1.2
    }
}

private val TraktError.status: TraktStatus
    get() = when (this) {
        TraktError.Offline -> TraktStatus.Offline
        is TraktError.Busy -> TraktStatus.Busy
        TraktError.SignedOut, TraktError.InvalidGrant -> TraktStatus.SignedOut
        TraktError.LimitReached -> TraktStatus.LimitReached
        TraktError.Rejected, TraktError.Unknown -> TraktStatus.Failed
    }
