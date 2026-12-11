package studio.gooofy.arclight.core.storage

import com.russhwolf.settings.Settings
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

class SessionStore(private val secureSettings: Settings) {
    private val serializer = ListSerializer(SourceSession.serializer())
    private val _sessions = MutableStateFlow(load())

    val sessions: StateFlow<List<SourceSession>> = _sessions.asStateFlow()

    @OptIn(ExperimentalUuidApi::class)
    val deviceId: String
        get() = secureSettings.getStringOrNull(DEVICE_ID_KEY)
            ?: Uuid.random().toString().also { secureSettings.putString(DEVICE_ID_KEY, it) }

    fun session(id: SourceId): SourceSession =
        _sessions.value.first { it.sourceId == id }

    fun save(session: SourceSession) = persist { sessions -> sessions.filterNot { it.sourceId == session.sourceId } + session }

    fun remove(id: SourceId) = persist { sessions -> sessions.filterNot { it.sourceId == id } }

    private fun persist(change: (List<SourceSession>) -> List<SourceSession>) {
        _sessions.update(change)
        secureSettings.putString(SESSIONS_KEY, Json.encodeToString(serializer, _sessions.value))
    }

    private fun load(): List<SourceSession> =
        secureSettings.getStringOrNull(SESSIONS_KEY)?.let { Json.decodeFromString(serializer, it) }.orEmpty()

    private companion object {
        const val SESSIONS_KEY = "source_sessions"
        const val DEVICE_ID_KEY = "device_id"
    }
}
