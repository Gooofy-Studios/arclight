package studio.gooofy.arclight.core.storage

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import studio.gooofy.arclight.core.model.LocalSubnet
import studio.gooofy.arclight.core.model.ServerDiscovery
import studio.gooofy.arclight.core.model.SourceConnector
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.isHomeAddress
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private const val PARALLEL_PROBES = 64
private val SEARCH_TIMEOUT = 5.seconds
private val NOT_FOUND_EXPIRY = 1.minutes
private const val REMEMBERED_ADDRESS_ATTEMPTS = 2
private val NATIVE_PORTS = listOf("http" to 8096, "https" to 8920)

class ServerNetwork(
    private val discovery: ServerDiscovery,
    private val localSubnet: () -> LocalSubnet?,
    private val preferences: PreferenceStore,
) {
    private val mutex = Mutex()
    private val notFound = mutableMapOf<Pair<String, LocalSubnet>, TimeSource.Monotonic.ValueTimeMark>()

    suspend fun isOnServerNetwork(connector: SourceConnector, session: SourceSession): Boolean? =
        session.serverId?.let { localAddress(connector, session) != null }

    suspend fun localAddress(connector: SourceConnector, session: SourceSession): String? = mutex.withLock {
        val serverId = session.serverId ?: return null
        val subnet = localSubnet() ?: return null
        val target = LocalTarget(connector, serverId, hostOf(session.baseUrl))
        preferences.getString(localAddressKey(serverId))?.let { if (target.stillAnswersAt(it)) return it }
        if (notFound[serverId to subnet]?.let { it.elapsedNow() < NOT_FOUND_EXPIRY } == true) return null
        val found = withTimeoutOrNull(SEARCH_TIMEOUT) { search(target, session, subnet) }
        if (found == null) {
            notFound[serverId to subnet] = TimeSource.Monotonic.markNow()
            return null
        }
        preferences.putString(localAddressKey(serverId), found)
        return found
    }

    private suspend fun search(target: LocalTarget, session: SourceSession, subnet: LocalSubnet): String? = coroutineScope {
        val result = CompletableDeferred<String?>()
        val searches = listOf(
            launch { target.firstAnswering(session.addresses.filter(::isHomeAddress))?.let(result::complete) },
            launch { target.firstAnswering(discovered(target.serverId))?.let(result::complete) },
            launch { target.firstAnswering(scanCandidates(session.baseUrl, subnet))?.let(result::complete) },
        )
        launch {
            searches.forEach { it.join() }
            result.complete(null)
        }
        result.await().also { coroutineContext.cancelChildren() }
    }

    private suspend fun discovered(serverId: String): List<String> =
        discovery.discover().filter { it.serverId == serverId }.map { it.address }

    private class LocalTarget(val connector: SourceConnector, val serverId: String, val certificateHost: String) {
        private val limit = Semaphore(PARALLEL_PROBES)

        suspend fun stillAnswersAt(address: String): Boolean =
            (1..REMEMBERED_ADDRESS_ATTEMPTS).any { answersAt(address) }

        suspend fun answersAt(address: String): Boolean =
            limit.withPermit { connector.probeOnLocalNetwork(address, certificateHost) }?.serverId == serverId

        suspend fun firstAnswering(addresses: List<String>): String? = coroutineScope {
            val result = CompletableDeferred<String?>()
            val probes = addresses.map { address -> async { if (answersAt(address)) result.complete(address) } }
            launch {
                probes.awaitAll()
                result.complete(null)
            }
            result.await().also { coroutineContext.cancelChildren() }
        }
    }
}

internal fun scanCandidates(baseUrl: String, subnet: LocalSubnet): List<String> {
    val scheme = baseUrl.substringBefore("://", "https")
    val authority = baseUrl.substringAfter("://").substringBefore('/')
    val path = baseUrl.substringAfter("://").substringAfter('/', "").let { if (it.isEmpty()) "" else "/$it" }
    val port = authority.substringAfter(':', "").takeIf { it.isNotEmpty() }?.let { ":$it" } ?: ""
    val hosts = subnet.neighbours
    val ownShape = hosts.map { host -> "$scheme://$host$port$path" }
    val nativePorts = NATIVE_PORTS.flatMap { (nativeScheme, nativePort) -> hosts.map { host -> "$nativeScheme://$host:$nativePort" } }
    return ownShape + nativePorts
}

private fun localAddressKey(serverId: String) = "server_local_address_$serverId"

private fun hostOf(url: String): String = url.substringAfter("://").substringBefore('/').substringBefore(':')
