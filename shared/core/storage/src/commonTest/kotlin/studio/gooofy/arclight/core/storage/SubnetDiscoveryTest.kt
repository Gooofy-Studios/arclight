package studio.gooofy.arclight.core.storage

import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.LocalSubnet
import studio.gooofy.arclight.core.model.ServerProbe
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.testing.TestSources
import kotlin.test.Test
import kotlin.test.assertEquals

class SubnetDiscoveryTest {
    private val sources = TestSources()

    private suspend fun found(subnet: LocalSubnet?) = SubnetDiscovery(sources.connectors) { subnet }.discover()

    @Test
    fun aServerThatIgnoresTheBroadcastIsFoundByItsPort() = runTest {
        sources.jellyfin.localProbes["http://192.168.1.91:8096"] = ServerProbe("jelly-1", emptyList(), "Office")

        assertEquals(
            listOf(DiscoveredServer(SourceKind.Jellyfin, "jelly-1", "Office", "http://192.168.1.91:8096")),
            found(LocalSubnet("192.168.1.5", 24)),
        )
    }

    @Test
    fun withoutALocalNetworkNothingIsFound() = runTest {
        assertEquals(emptyList(), found(null))
    }
}
