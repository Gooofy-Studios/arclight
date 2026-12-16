package studio.gooofy.arclight.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

enum class SourceKind { Emby }

@Serializable
data class SourceSession(
    val sourceId: SourceId,
    val kind: SourceKind,
    val name: String,
    val baseUrl: String,
    val userId: String,
    val accessToken: String,
    val deviceId: String,
    val username: String? = null,
    val password: String? = null,
    val serverId: String? = null,
    val addresses: List<String> = emptyList(),
    val profileId: String = MAIN_PROFILE_ID,
    @Transient val maxRating: ContentRating? = null,
)

data class ServerProbe(val serverId: String, val addresses: List<String>)

data class AuthRequest(
    val baseUrl: String,
    val username: String,
    val password: String,
    val deviceId: String,
)

data class DiscoveredServer(val kind: SourceKind, val serverId: String, val name: String, val address: String)

fun interface ServerDiscovery {
    suspend fun discover(): List<DiscoveredServer>
}
