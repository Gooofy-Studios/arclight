package studio.gooofy.arclight.core.storage

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.concurrent.Volatile
import studio.gooofy.arclight.core.model.ServerProbe
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.isHomeAddress

class ConnectionResolver(
    private val connectors: SourceConnectors,
    private val sessionStore: SessionStore,
) {
    private val mutex = Mutex()
    @Volatile
    private var checked = emptySet<SourceId>()

    suspend fun connected(id: SourceId): SourceSession = mutex.withLock {
        val session = sessionStore.session(id)
        if (id in checked) return session
        checked = checked + id
        resolve(session)
    }

    suspend fun reconnect(id: SourceId): SourceSession? = mutex.withLock {
        val session = sessionStore.session(id)
        checked = checked + id
        resolve(session).takeIf { it.baseUrl != session.baseUrl }
    }

    fun recheck() {
        checked = emptySet()
    }

    private suspend fun resolve(session: SourceSession): SourceSession {
        val (home, away) = (listOf(session.baseUrl) + session.addresses).distinct().partition(::isHomeAddress)
        val (address, probe) = firstAnswering(session, home) ?: firstAnswering(session, away) ?: return session
        return remember(session, address, probe)
    }

    private suspend fun firstAnswering(session: SourceSession, addresses: List<String>): Pair<String, ServerProbe>? =
        coroutineScope { addresses.map { address -> async { probe(session, address)?.let { address to it } } }.awaitAll() }
            .firstNotNullOfOrNull { it }

    private suspend fun probe(session: SourceSession, address: String): ServerProbe? =
        connectors[session.kind].probe(address)?.takeIf { session.serverId == null || it.serverId == session.serverId }

    private fun remember(session: SourceSession, address: String, probe: ServerProbe): SourceSession {
        val updated = session.copy(
            baseUrl = address,
            serverId = probe.serverId,
            addresses = (listOf(address) + session.addresses + probe.addresses).distinct(),
        )
        if (updated != session) sessionStore.saveSynced(updated)
        return updated
    }
}
