package studio.gooofy.arclight.features.cast.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.features.cast.domain.CastChannel
import studio.gooofy.arclight.features.cast.domain.CastIdentity
import studio.gooofy.arclight.features.cast.domain.CastTransport
import studio.gooofy.arclight.features.cast.domain.DeviceCasting
import studio.gooofy.arclight.features.cast.domain.NearbyDevice
import studio.gooofy.arclight.features.cast.domain.NearbyNetwork

internal class ArclightDevices(
    private val transport: CastTransport,
    private val network: NearbyNetwork,
    private val sessions: SessionStore,
    client: ClientInfo,
) : DeviceCasting {
    override val deviceName: String = client.deviceName

    fun nearby(): Flow<List<NearbyDevice>> = network.browse().map { devices -> devices.filter { it.id != sessions.deviceId } }

    override fun identity(sourceId: SourceId): CastIdentity? {
        val session = sessions.sessions.value.firstOrNull { it.sourceId == sourceId } ?: return null
        val serverId = session.serverId ?: return null
        return CastIdentity(serverId, session.userId, session.username.orEmpty())
    }

    override suspend fun connect(device: NearbyDevice): CastChannel = transport.connect(device.host, device.port)
}
