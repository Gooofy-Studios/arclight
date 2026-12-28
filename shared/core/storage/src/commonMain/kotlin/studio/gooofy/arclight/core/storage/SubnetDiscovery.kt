package studio.gooofy.arclight.core.storage

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.LocalSubnet
import studio.gooofy.arclight.core.model.ServerDiscovery
import studio.gooofy.arclight.core.model.SourceConnectors

private const val PARALLEL_HOSTS = 64
private const val DEFAULT_PORT = 8096

class SubnetDiscovery(
    private val connectors: SourceConnectors,
    private val localSubnet: () -> LocalSubnet?,
) : ServerDiscovery {
    override suspend fun discover(): List<DiscoveredServer> = coroutineScope {
        val limit = Semaphore(PARALLEL_HOSTS)
        localSubnet()?.neighbours.orEmpty()
            .map { host -> async { limit.withPermit { connectors.discoverAt("http://$host:$DEFAULT_PORT") } } }
            .awaitAll()
            .filterNotNull()
    }
}
