package studio.gooofy.arclight.features.sources

import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.model.ServerProbe
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class LinkedServerConnectionTest {
    private val home = "http://192.168.1.5:32400"
    private val moved = "http://192.168.1.9:32400"
    private val relay = "https://5-6-7-8.abc.plex.direct:8443"
    private val session = testSession(baseUrl = home).copy(kind = SourceKind.Plex, serverId = "den-id", addresses = listOf(home))
    private val sources = TestSources(session).apply { plex.currentAddresses = listOf(moved, relay) }

    @Test
    fun aMovedServerIsFoundAtItsCurrentAddress() = runTest {
        answers(moved, relay)

        assertEquals(moved, sources.resolver.connected(session.sourceId).baseUrl)
    }

    @Test
    fun theRelayIsUsedLastAndNotRemembered() = runTest {
        answers(relay)

        val connected = sources.resolver.connected(session.sourceId)

        assertEquals(relay, connected.baseUrl)
        assertFalse(relay in connected.addresses)
    }

    @Test
    fun aServerBackAtHomeLeavesTheRelay() = runTest {
        answers(relay)
        sources.resolver.connected(session.sourceId)
        answers(home, relay)
        sources.resolver.recheck()

        assertEquals(home, sources.resolver.connected(session.sourceId).baseUrl)
    }

    private fun answers(vararg addresses: String) {
        sources.plex.probes.clear()
        addresses.forEach { sources.plex.probes[it] = ServerProbe("den-id", emptyList()) }
    }
}
