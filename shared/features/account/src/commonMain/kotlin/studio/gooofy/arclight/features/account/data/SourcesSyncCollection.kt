package studio.gooofy.arclight.features.account.data

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.model.AuthRequest
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.storage.SecureStore
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.features.account.domain.Exported
import studio.gooofy.arclight.features.account.domain.SyncCollection

class SourcesSyncCollection(
    private val sessions: SessionStore,
    private val connectors: SourceConnectors,
    private val secureStore: SecureStore,
) : SyncCollection {
    override val name: String = SessionStore.COLLECTION

    override fun localKeys(): List<String> = sessions.sessions.value.filter { it.password != null }.map { it.sourceId.value }

    override fun export(key: String): Exported {
        val session = find(key) ?: return Exported.Absent
        val source = session.toSynced() ?: return Exported.LocalOnly
        return Exported.Present(json.encodeToString(SyncedSource.serializer(), source))
    }

    override suspend fun apply(key: String, value: String?) {
        updateUnresolved { it - key }
        val source = value?.let { json.decodeFromString(SyncedSource.serializer(), it) }
        if (source == null) sessions.removeSynced(SourceId(key)) else connect(key, source)
    }

    override suspend fun retry() {
        unresolved().forEach { (key, source) -> apply(key, json.encodeToString(SyncedSource.serializer(), source)) }
    }

    private suspend fun connect(key: String, source: SyncedSource) {
        if (find(key) != null) return
        val session = (listOf(source.baseUrl) + source.addresses).distinct().firstNotNullOfOrNull { signIn(source, it) }
        if (session == null) updateUnresolved { it + (key to source) }
        else sessions.saveSynced(session.copy(sourceId = SourceId(key), username = source.username, password = source.password))
    }

    private suspend fun signIn(source: SyncedSource, address: String): SourceSession? = try {
        connectors[source.kind].authenticate(AuthRequest(address, source.username, source.password, sessions.deviceId))
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun find(key: String): SourceSession? = sessions.sessions.value.firstOrNull { it.sourceId.value == key }

    private fun SourceSession.toSynced(): SyncedSource? {
        val username = username ?: return null
        val password = password ?: return null
        return SyncedSource(kind, baseUrl, username, password, addresses)
    }

    private fun unresolved(): Map<String, SyncedSource> =
        secureStore.getString(UNRESOLVED_KEY)?.let { json.decodeFromString(unresolvedSerializer, it) }.orEmpty()

    private fun updateUnresolved(transform: (Map<String, SyncedSource>) -> Map<String, SyncedSource>) {
        val updated = transform(unresolved())
        if (updated.isEmpty()) secureStore.remove(UNRESOLVED_KEY) else secureStore.putString(UNRESOLVED_KEY, json.encodeToString(unresolvedSerializer, updated))
    }

    @Serializable
    private data class SyncedSource(
        val kind: SourceKind,
        val baseUrl: String,
        val username: String,
        val password: String,
        val addresses: List<String> = emptyList(),
    )

    private companion object {
        const val UNRESOLVED_KEY = "sync_unresolved_sources"
        val json = Json { ignoreUnknownKeys = true }
        val unresolvedSerializer = MapSerializer(String.serializer(), SyncedSource.serializer())
    }
}
