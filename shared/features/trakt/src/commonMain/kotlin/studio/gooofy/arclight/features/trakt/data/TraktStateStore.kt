package studio.gooofy.arclight.features.trakt.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.features.trakt.domain.QueuedChange

@Serializable
data class TraktSyncState(
    val connectionId: String,
    val watchedActivity: String? = null,
    val queue: List<QueuedChange> = emptyList(),
    val sent: Map<String, List<Long>> = emptyMap(),
    val pendingImports: Map<String, Set<String>> = emptyMap(),
)

@Serializable
private data class WatchedSnapshot(val connectionId: String, val times: Map<String, Long>)

class TraktStateStore(private val preferences: PreferenceStore) {
    private val mutex = Mutex()
    private val states = mutableMapOf<String, TraktSyncState>()
    private val _waiting = MutableStateFlow(0)

    val waiting: StateFlow<Int> = _waiting.asStateFlow()

    suspend fun state(profileId: String, connectionId: String): TraktSyncState = mutex.withLock {
        stored(profileId, connectionId).also { _waiting.value = it.queue.size }
    }

    suspend fun update(profileId: String, connectionId: String, change: (TraktSyncState) -> TraktSyncState): TraktSyncState = mutex.withLock {
        val changed = change(stored(profileId, connectionId))
        states[profileId] = changed
        write("$STATE_KEY.$profileId", TraktSyncState.serializer(), changed)
        _waiting.value = changed.queue.size
        changed
    }

    fun knownWatches(profileId: String, connectionId: String): Map<String, Long>? =
        read("$WATCHED_KEY.$profileId", WatchedSnapshot.serializer())?.takeIf { it.connectionId == connectionId }?.times

    fun saveKnownWatches(profileId: String, connectionId: String, times: Map<String, Long>) =
        write("$WATCHED_KEY.$profileId", WatchedSnapshot.serializer(), WatchedSnapshot(connectionId, times))

    suspend fun clear(profileId: String) = mutex.withLock {
        states.remove(profileId)
        preferences.putString("$STATE_KEY.$profileId", "")
        preferences.putString("$WATCHED_KEY.$profileId", "")
        _waiting.value = 0
    }

    private fun stored(profileId: String, connectionId: String): TraktSyncState {
        val state = states[profileId] ?: read("$STATE_KEY.$profileId", TraktSyncState.serializer())
        return (state?.takeIf { it.connectionId == connectionId } ?: TraktSyncState(connectionId)).also { states[profileId] = it }
    }

    private fun <T> write(key: String, serializer: KSerializer<T>, value: T) = preferences.putString(key, json.encodeToString(serializer, value))

    private fun <T> read(key: String, serializer: KSerializer<T>): T? = try {
        preferences.getString(key)?.ifEmpty { null }?.let { json.decodeFromString(serializer, it) }
    } catch (_: SerializationException) {
        null
    }

    private companion object {
        const val STATE_KEY = "trakt_state"
        const val WATCHED_KEY = "trakt_watched"
        val json = Json { ignoreUnknownKeys = true }
    }
}
