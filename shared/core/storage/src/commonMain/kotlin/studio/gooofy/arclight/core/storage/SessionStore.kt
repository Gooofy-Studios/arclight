package studio.gooofy.arclight.core.storage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class SessionStore(private val secureStore: SecureStore, private val edits: SyncEdits = SyncEdits.None) {
    private val serializer = ListSerializer(SourceSession.serializer())
    private val _sessions = MutableStateFlow(load())

    val sessions: StateFlow<List<SourceSession>> = _sessions.asStateFlow()

    @OptIn(ExperimentalUuidApi::class)
    val deviceId: String
        get() = secureStore.getString(DEVICE_ID_KEY)
            ?: Uuid.random().toString().also { secureStore.putString(DEVICE_ID_KEY, it) }

    fun session(id: SourceId): SourceSession =
        _sessions.value.first { it.sourceId == id }

    fun save(session: SourceSession) {
        saveSynced(session)
        edits.edited(COLLECTION, session.sourceId.value)
    }

    fun remove(id: SourceId) {
        removeSynced(id)
        edits.edited(COLLECTION, id.value)
    }

    fun saveSynced(session: SourceSession) = persist { sessions ->
        if (sessions.none { it.sourceId == session.sourceId }) sessions + session
        else sessions.map { if (it.sourceId == session.sourceId) session else it }
    }

    fun removeSynced(id: SourceId) = persist { sessions -> sessions.filterNot { it.sourceId == id } }

    private fun persist(change: (List<SourceSession>) -> List<SourceSession>) {
        _sessions.update(change)
        secureStore.putString(SESSIONS_KEY, Json.encodeToString(serializer, _sessions.value))
    }

    private fun load(): List<SourceSession> =
        secureStore.getString(SESSIONS_KEY)?.let { Json.decodeFromString(serializer, it) }.orEmpty()

    companion object {
        const val COLLECTION = "sources"
        private const val SESSIONS_KEY = "source_sessions"
        private const val DEVICE_ID_KEY = "device_id"
    }
}
