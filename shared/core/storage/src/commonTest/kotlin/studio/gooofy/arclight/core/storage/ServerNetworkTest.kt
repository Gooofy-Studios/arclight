package studio.gooofy.arclight.core.storage

import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.LocalSubnet
import studio.gooofy.arclight.core.model.ServerProbe
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ServerNetworkTest {
    private val server = testSession().copy(baseUrl = "https://media.example.com/emby", serverId = "emby-1")
    private val sources = TestSources(server).apply { localSubnet = LocalSubnet("192.168.1.5", 24) }

    private suspend fun isOnServerNetwork() = sources.serverNetwork.isOnServerNetwork(sources.connector, server)

    @Test
    fun theServerFoundBehindItsProxyOnTheLocalNetworkMeansHome() = runTest {
        sources.connector.localProbes["https://192.168.1.222/emby"] = ServerProbe("emby-1", emptyList())

        assertEquals(true, isOnServerNetwork())
    }

    @Test
    fun theServerOnItsOwnPortMeansHome() = runTest {
        sources.connector.localProbes["http://192.168.1.40:8096"] = ServerProbe("emby-1", emptyList())

        assertEquals(true, isOnServerNetwork())
    }

    @Test
    fun aDiscoveredServerMeansHome() = runTest {
        sources.discovered = listOf(DiscoveredServer(SourceKind.Emby, "emby-1", "Home", "http://10.8.0.2:8096"))
        sources.connector.localProbes["http://10.8.0.2:8096"] = ServerProbe("emby-1", emptyList())

        assertEquals(true, isOnServerNetwork())
    }

    @Test
    fun anotherServerOnTheLocalNetworkMeansAway() = runTest {
        sources.connector.localProbes["http://192.168.1.40:8096"] = ServerProbe("someone-else", emptyList())

        assertEquals(false, isOnServerNetwork())
    }

    @Test
    fun aSearchThatRunsOutOfTimeMeansAway() = runTest {
        sources.connector.localProbesHang = true

        assertEquals(false, isOnServerNetwork())
    }

    @Test
    fun withoutALocalNetworkItIsAway() = runTest {
        sources.localSubnet = null

        assertEquals(false, isOnServerNetwork())
    }

    @Test
    fun aServerWithoutAnIdIsUnknown() = runTest {
        assertEquals(null, sources.serverNetwork.isOnServerNetwork(sources.connector, server.copy(serverId = null)))
    }

    @Test
    fun aRememberedAddressThatMissesOnceIsStillHome() = runTest {
        sources.connector.localProbes["https://192.168.1.222/emby"] = ServerProbe("emby-1", emptyList())
        isOnServerNetwork()
        sources.connector.localProbes.clear()
        sources.connector.localProbes["https://192.168.1.222/emby"] = ServerProbe("emby-1", emptyList())
        sources.connector.localProbeMisses = 1

        assertEquals(true, isOnServerNetwork())
    }

    @Test
    fun theFoundAddressIsRememberedAfterARestart() = runTest {
        sources.connector.localProbes["https://192.168.1.222/emby"] = ServerProbe("emby-1", emptyList())
        isOnServerNetwork()
        val restarted = ServerNetwork({ emptyList() }, { LocalSubnet("10.0.0.5", 24) }, sources.localPreferences)

        assertEquals(true, restarted.isOnServerNetwork(sources.connector, server))
    }

    @Test
    fun scansTheServersOwnAddressShapeOnEveryHostFirst() {
        val candidates = scanCandidates("https://media.example.com/emby", LocalSubnet("192.168.1.5", 24))

        assertTrue(candidates.take(253).all { it.endsWith("/emby") })
    }

    @Test
    fun scansTheServersOwnPortAndPathPlusEmbyDefaults() {
        val candidates = scanCandidates("https://media.example.com/emby", LocalSubnet("192.168.1.5", 24))

        assertEquals(253 * 3, candidates.size)
        assertTrue("https://192.168.1.222/emby" in candidates)
        assertTrue("http://192.168.1.222:8096" in candidates)
        assertTrue("https://192.168.1.222:8920" in candidates)
        assertTrue(candidates.none { it.substringAfter("://").substringBefore("/").substringBefore(":") == "192.168.1.5" })
    }
}
