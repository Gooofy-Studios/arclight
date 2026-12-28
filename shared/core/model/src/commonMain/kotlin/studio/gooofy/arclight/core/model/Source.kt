package studio.gooofy.arclight.core.model

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

enum class SourceKind(val label: String, val filtersByFormat: Boolean, val linksAccount: Boolean = false, val hasFavorites: Boolean = true) {
    Emby("Emby", filtersByFormat = true),
    Jellyfin("Jellyfin", filtersByFormat = false),
    Plex("Plex", filtersByFormat = true, linksAccount = true, hasFavorites = false),
}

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
    val accountToken: String? = null,
    val removedAddresses: List<String> = emptyList(),
    @Transient val maxRating: ContentRating? = null,
)

data class ServerProbe(val serverId: String, val addresses: List<String>, val name: String? = null)

data class IdentifiedServer(val kind: SourceKind, val serverId: String)

data class AuthRequest(
    val baseUrl: String,
    val username: String,
    val password: String,
    val deviceId: String,
    val accountToken: String? = null,
    val serverId: String? = null,
)

data class DiscoveredServer(val kind: SourceKind, val serverId: String, val name: String, val address: String)

fun interface ServerDiscovery {
    suspend fun discover(): List<DiscoveredServer>
}

class CombinedDiscovery(private val discoveries: List<ServerDiscovery>) : ServerDiscovery {
    override suspend fun discover(): List<DiscoveredServer> = coroutineScope {
        discoveries.map { async { it.discover() } }.awaitAll().flatten().distinctBy { it.serverId }
    }
}
