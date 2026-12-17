package studio.gooofy.arclight.features.cast

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.cast.data.ArclightDevices
import studio.gooofy.arclight.features.cast.domain.CastIdentity
import studio.gooofy.arclight.features.cast.domain.NearbyDevice
import kotlin.test.Test
import kotlin.test.assertEquals

class ArclightDevicesTest {
    private val sources = TestSources(testSession(id = "home").copy(serverId = "emby-server"))
    private val network = FakeNearbyNetwork()
    private val devices = ArclightDevices(FakeTransport(), network, sources.sessionStore, ClientInfo("Arclight", "1", "iPhone", "en"))

    @Test
    fun nearbyDevicesLeaveOutThisDevice() = runTest {
        val tv = NearbyDevice("tv", "Living room", "10.0.0.20", 50_000)
        network.devices.value = listOf(NearbyDevice(sources.sessionStore.deviceId, "This phone", "10.0.0.10", 50_001), tv)

        assertEquals(listOf(tv), devices.nearby().first())
    }

    @Test
    fun castsCarryTheServerAndAccountOfTheSource() {
        assertEquals(CastIdentity("emby-server", "user", ""), devices.identity(SourceId("home")))
    }
}
