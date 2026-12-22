package studio.gooofy.arclight.core.network

import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

class LocalProbes {
    private val clients = mutableMapOf<String, HttpClient>()
    private val lock = Mutex()

    suspend fun <T> probe(certificateHost: String, request: suspend (HttpClient) -> T?): T? = probeWithin(LOCAL_PROBE_TIMEOUT) {
        request(lock.withLock { clients.getOrPut(certificateHost) { createLocalProbeClient(certificateHost, LOCAL_PROBE_TIMEOUT) } })
    }
}

suspend fun <T> probeWithin(timeoutMillis: Long = PROBE_TIMEOUT, request: suspend () -> T?): T? = try {
    withTimeoutOrNull(timeoutMillis) { request() }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

const val PROBE_TIMEOUT = 2_000L
private const val LOCAL_PROBE_TIMEOUT = 700L
