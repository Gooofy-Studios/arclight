package studio.gooofy.arclight.core.storage

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ServerProbe
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SourceAccessTest {
    private val home = "http://192.168.1.10:8096"
    private val away = "https://media.example.com"
    private val server = testSession().copy(baseUrl = home, serverId = "emby-1", addresses = listOf(home, away))
    private val sources = TestSources(server)

    private suspend fun usedAddress() = sources.access.withSource(server.sourceId) { it.baseUrl }

    @Test
    fun theLastWorkingAddressIsKeptWhenItAnswers() = runTest {
        sources.connector.probes[home] = ServerProbe("emby-1", listOf(home, away))
        sources.connector.probes[away] = ServerProbe("emby-1", listOf(home, away))

        assertEquals(home, usedAddress())
    }

    @Test
    fun theHomeAddressIsPreferredWhenItAnswers() = runTest {
        sources.sessionStore.saveSynced(server.copy(baseUrl = away))
        sources.connector.probes[home] = ServerProbe("emby-1", emptyList())
        sources.connector.probes[away] = ServerProbe("emby-1", emptyList())

        assertEquals(home, usedAddress())
    }

    @Test
    fun anotherAddressIsUsedWhenTheLastOneIsGone() = runTest {
        sources.connector.probes[away] = ServerProbe("emby-1", listOf(home, away))

        assertEquals(away, usedAddress())
        assertEquals(away, sources.sessionStore.session(server.sourceId).baseUrl)
    }

    @Test
    fun aDifferentServerAtTheSameAddressIsIgnored() = runTest {
        sources.connector.probes[away] = ServerProbe("someone-else", emptyList())

        assertEquals(home, usedAddress())
    }

    @Test
    fun addressesTheServerReportsAreRemembered() = runTest {
        val tailscale = "http://100.64.0.5:8096"
        sources.connector.probes[home] = ServerProbe("emby-1", listOf(home, tailscale))

        usedAddress()

        assertEquals(listOf(home, away, tailscale), sources.sessionStore.session(server.sourceId).addresses)
    }

    @Test
    fun anUnreachableRequestSwitchesAddressAndRetries() = runTest {
        sources.connector.probes[home] = ServerProbe("emby-1", emptyList())
        usedAddress()
        sources.connector.probes.remove(home)
        sources.connector.probes[away] = ServerProbe("emby-1", emptyList())

        val used = sources.access.withSource(server.sourceId) { session ->
            if (session.baseUrl == home) throw AppException(AppError.Unreachable)
            session.baseUrl
        }

        assertEquals(away, used)
    }

    @Test
    fun anUnreachableServerStillReportsTheError() = runTest {
        assertFailsWith<AppException> {
            sources.access.withSource(server.sourceId) { throw AppException(AppError.Unreachable) }
        }
    }

    @Test
    fun aMissingServerIsReportedAsSignedOut() = runTest {
        sources.sessionStore.remove(server.sourceId)

        val failure = assertFailsWith<AppException> { usedAddress() }

        assertEquals(AppError.SignedOut, failure.error)
    }

    @Test
    fun replacingALoginNeverLeavesTheProfileWithoutServers() = runTest {
        val shown = mutableListOf<List<String>>()
        val watching = launch(Dispatchers.Unconfined) { sources.sessionStore.sessions.collect { sessions -> shown += sessions.map { it.sourceId.value } } }

        sources.sessionStore.replace(server, testSession(id = "other-user"))

        assertEquals(listOf(listOf(server.sourceId.value), listOf("other-user")), shown)
        watching.cancel()
    }

    @Test
    fun aServerBeingLookedUpDoesNotHoldUpTheOthers() = runTest {
        val other = testSession(id = "other").copy(baseUrl = "http://192.168.1.20:8096")
        sources.sessionStore.save(other)
        sources.connector.probesAfter[home] = Job()
        val waiting = launch { usedAddress() }
        runCurrent()

        assertEquals(other.baseUrl, sources.access.withSource(other.sourceId) { it.baseUrl })
        assertTrue(waiting.isActive)
        waiting.cancel()
    }

    @Test
    fun requestsThatFailTogetherShareOneLookup() = runTest {
        usedAddress()
        val failure = Job()
        val probesBefore = sources.connector.probeCount
        val requests = List(4) {
            async {
                assertFailsWith<AppException> {
                    sources.access.withSource(server.sourceId) {
                        failure.join()
                        throw AppException(AppError.Unreachable)
                    }
                }
            }
        }
        runCurrent()

        failure.complete()
        requests.awaitAll()

        assertEquals(server.addresses.size, sources.connector.probeCount - probesBefore)
    }

    @Test
    fun aRecheckProbesAgain() = runTest {
        sources.connector.probes[home] = ServerProbe("emby-1", emptyList())
        usedAddress()
        sources.connector.probes.remove(home)
        sources.connector.probes[away] = ServerProbe("emby-1", emptyList())

        sources.access.recheck()

        assertEquals(away, usedAddress())
    }
}
