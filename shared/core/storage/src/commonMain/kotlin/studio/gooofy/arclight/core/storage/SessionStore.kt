package studio.gooofy.arclight.core.storage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.MAIN_PROFILE_ID
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class SessionStore(
    private val secureStore: SecureStore,
    private val profiles: ProfileStore,
    private val edits: SyncEdits = SyncEdits.None,
) {
    private val serializer = ListSerializer(SourceSession.serializer())
    private var stored = load()
    private val _sessions = MutableStateFlow(visible())
    private var guests = emptyMap<SourceId, SourceSession>()

    val sessions: StateFlow<List<SourceSession>> = _sessions.asStateFlow()

    val allSessions: List<SourceSession>
        get() = stored

    val activeProfileId: String
        get() = profiles.active.id

    @OptIn(ExperimentalUuidApi::class)
    val deviceId: String
        get() = secureStore.getString(DEVICE_ID_KEY)
            ?: Uuid.random().toString().also { secureStore.putString(DEVICE_ID_KEY, it) }

    fun deviceId(profileId: String): String = if (profileId == MAIN_PROFILE_ID) deviceId else "$deviceId-$profileId"

    fun session(id: SourceId): SourceSession =
        _sessions.value.firstOrNull { it.sourceId == id } ?: guests[id] ?: throw AppException(AppError.SignedOut)

    fun guest(session: SourceSession): SourceId {
        val id = SourceId("$GUEST_PREFIX${session.serverId ?: session.sourceId.value}/${session.userId}")
        guests = guests + (id to session.copy(sourceId = id, maxRating = null))
        return id
    }

    fun guestOf(serverId: String, userId: String): SourceId? =
        guests.values.firstOrNull { it.serverId == serverId && it.userId == userId }?.sourceId

    fun save(session: SourceSession) {
        saveSynced(session)
        edits.edited(COLLECTION, syncKey(session))
    }

    fun replace(current: SourceSession, session: SourceSession) {
        if (current.matches(session)) return save(session)
        persist { sessions -> sessions.filterNot { it.matches(session) }.map { if (it.matches(current)) session else it } }
        edits.edited(COLLECTION, syncKey(current))
        edits.edited(COLLECTION, syncKey(session))
    }

    fun remove(id: SourceId) {
        val session = stored.firstOrNull { it.sourceId == id && it.profileId == activeProfileId } ?: return
        remove(session)
    }

    fun remove(session: SourceSession) {
        removeSynced(syncKey(session))
        edits.edited(COLLECTION, syncKey(session))
    }

    fun saveSynced(session: SourceSession) {
        if (session.sourceId in guests) {
            guests = guests + (session.sourceId to session)
            return
        }
        persist { sessions ->
            if (sessions.none { it.matches(session) }) sessions + session
            else sessions.map { if (it.matches(session)) session else it }
        }
    }

    fun removeSynced(key: String) = persist { sessions -> sessions.filterNot { syncKey(it) == key } }

    fun refresh() {
        _sessions.value = visible()
    }

    private fun persist(change: (List<SourceSession>) -> List<SourceSession>) {
        stored = change(stored)
        secureStore.putString(SESSIONS_KEY, Json.encodeToString(serializer, stored))
        refresh()
    }

    private fun visible(): List<SourceSession> {
        val profile = profiles.active
        val rating = profile.ratingLimit
        return stored.filter { it.profileId == profile.id }.map { it.copy(maxRating = rating) }
    }

    private fun load(): List<SourceSession> =
        secureStore.getString(SESSIONS_KEY)?.let { Json.decodeFromString(serializer, it) }.orEmpty().let(::restoreHidden)

    // Up to 0.9.7, sync split "emby:https://host" at its first slash and saved the server under a profile named "emby:https:".
    private fun restoreHidden(sessions: List<SourceSession>): List<SourceSession> {
        val (hidden, kept) = sessions.partition { ':' in it.profileId }
        return (kept + hidden.map { it.copy(sourceId = SourceId(syncKey(it)), profileId = MAIN_PROFILE_ID) }).distinctBy(::syncKey)
    }

    private fun SourceSession.matches(other: SourceSession) = sourceId == other.sourceId && profileId == other.profileId

    companion object {
        const val COLLECTION = "sources"
        private const val SESSIONS_KEY = "source_sessions"
        private const val DEVICE_ID_KEY = "device_id"
        private const val GUEST_PREFIX = "guest/"

        fun syncKey(session: SourceSession): String =
            if (session.profileId == MAIN_PROFILE_ID) session.sourceId.value
            else "${session.profileId}/${session.sourceId.value}"

        fun profileId(syncKey: String): String =
            syncKey.substringBefore('/', MAIN_PROFILE_ID).takeUnless { ':' in it } ?: MAIN_PROFILE_ID
    }
}
