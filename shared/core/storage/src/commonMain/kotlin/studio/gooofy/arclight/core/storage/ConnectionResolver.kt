package studio.gooofy.arclight.core.storage

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.concurrent.Volatile
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ServerProbe
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.isHomeAddress
import studio.gooofy.arclight.core.model.isRelayAddress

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
        val known = (listOf(session.baseUrl) + session.addresses).distinct()
        val answering = firstReachable(session, known.filterNot(::isRelayAddress)) ?: firstRefreshed(session, known)
        val (address, probe) = answering ?: return session
        return remember(session, address, probe)
    }

    private suspend fun firstRefreshed(session: SourceSession, known: List<String>): Pair<String, ServerProbe>? {
        val (relays, direct) = currentAddresses(session).partition(::isRelayAddress)
        return firstReachable(session, direct - known.toSet()) ?: firstAnswering(session, (relays + known.filter(::isRelayAddress)).distinct())
    }

    private suspend fun currentAddresses(session: SourceSession): List<String> = try {
        connectors[session.kind].currentAddresses(session)
    } catch (_: AppException) {
        emptyList()
    }

    private suspend fun firstReachable(session: SourceSession, addresses: List<String>): Pair<String, ServerProbe>? {
        val (home, away) = addresses.partition(::isHomeAddress)
        return firstAnswering(session, home) ?: firstAnswering(session, away)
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
            addresses = (listOf(address) + session.addresses + probe.addresses).distinct().filterNot(::isRelayAddress),
        )
        if (updated != session) sessionStore.saveSynced(updated)
        return updated
    }
}
