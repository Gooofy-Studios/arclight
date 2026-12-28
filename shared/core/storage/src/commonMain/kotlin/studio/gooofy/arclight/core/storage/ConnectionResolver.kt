package studio.gooofy.arclight.core.storage

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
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
    private val serverNetwork: ServerNetwork,
) {
    private val mutex = Mutex()
    private val lookups = mutableMapOf<SourceId, Lookup>()
    private val checked = MutableStateFlow(emptySet<SourceId>())

    suspend fun connected(id: SourceId): SourceSession = lookupOf(id).mutex.withLock {
        val session = sessionStore.session(id)
        if (id in checked.value) return session
        checked.update { it + id }
        resolve(session)
    }

    suspend fun reconnect(failed: SourceSession): SourceSession? {
        val lookup = lookupOf(failed.sourceId)
        val finishedBefore = lookup.finished
        return lookup.mutex.withLock {
            val session = sessionStore.session(failed.sourceId)
            val isAnswered = lookup.finished != finishedBefore || session.baseUrl != failed.baseUrl
            val current = if (isAnswered) session else lookUpAgain(session, lookup)
            current.takeIf { it.baseUrl != failed.baseUrl }
        }
    }

    fun recheck() {
        checked.value = emptySet()
    }

    private suspend fun lookupOf(id: SourceId): Lookup = mutex.withLock { lookups.getOrPut(id, ::Lookup) }

    private suspend fun lookUpAgain(session: SourceSession, lookup: Lookup): SourceSession {
        checked.update { it + session.sourceId }
        return resolve(session, searchesHome = true).also { lookup.finished++ }
    }

    private suspend fun resolve(session: SourceSession, searchesHome: Boolean = false): SourceSession {
        val known = (listOf(session.baseUrl) + session.addresses).distinct()
        val answering = firstReachable(session, known.filterNot(::isRelayAddress))
            ?: firstRefreshed(session, known)
            ?: if (searchesHome) movedAtHome(session, known) else null
        val (address, probe) = answering ?: return session
        return remember(session, address, probe)
    }

    private suspend fun firstRefreshed(session: SourceSession, known: List<String>): Pair<String, ServerProbe>? {
        val (relays, direct) = currentAddresses(session).partition(::isRelayAddress)
        return firstReachable(session, direct - known.toSet()) ?: firstAnswering(session, (relays + known.filter(::isRelayAddress)).distinct())
    }

    private suspend fun movedAtHome(session: SourceSession, known: List<String>): Pair<String, ServerProbe>? {
        if (known.none(::isHomeAddress)) return null
        val address = serverNetwork.localAddress(connectors[session.kind], session) ?: return null
        return firstAnswering(session, listOf(address))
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

    private suspend fun remember(session: SourceSession, address: String, probe: ServerProbe): SourceSession = mutex.withLock {
        val updated = session.copy(
            baseUrl = address,
            serverId = probe.serverId,
            addresses = (listOf(address) + session.addresses + (probe.addresses - session.removedAddresses.toSet())).distinct().filterNot(::isRelayAddress),
            removedAddresses = session.removedAddresses - address,
        )
        if (updated != session) sessionStore.saveSynced(updated)
        updated
    }

    private class Lookup {
        val mutex = Mutex()

        @Volatile
        var finished = 0
    }
}
