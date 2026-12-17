package studio.gooofy.arclight.features.cast.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import studio.gooofy.arclight.core.model.SourceId

data class CastIdentity(val serverId: String, val userId: String, val userName: String)

data class CastInvitation(val id: Long, val senderName: String, val title: String)

interface CastRemote {
    val commands: Flow<CastMessage>
    val invitation: StateFlow<CastInvitation?>

    fun report(message: CastMessage)

    fun accept(invitation: CastInvitation)

    fun decline(invitation: CastInvitation)

    object None : CastRemote {
        override val commands: Flow<CastMessage> = emptyFlow()
        override val invitation: StateFlow<CastInvitation?> = MutableStateFlow<CastInvitation?>(null).asStateFlow()

        override fun report(message: CastMessage) = Unit

        override fun accept(invitation: CastInvitation) = Unit

        override fun decline(invitation: CastInvitation) = Unit
    }
}

interface DeviceCasting {
    val deviceName: String

    fun identity(sourceId: SourceId): CastIdentity?

    suspend fun connect(device: NearbyDevice): CastChannel

    object None : DeviceCasting {
        override val deviceName: String = ""

        override fun identity(sourceId: SourceId): CastIdentity? = null

        override suspend fun connect(device: NearbyDevice): CastChannel = error("Casting is unavailable")
    }
}
