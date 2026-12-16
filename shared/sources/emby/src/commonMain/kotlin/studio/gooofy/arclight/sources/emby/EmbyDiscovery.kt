package studio.gooofy.arclight.sources.emby

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.ServerDiscovery
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.network.broadcastQuery

class EmbyDiscovery : ServerDiscovery {
    override suspend fun discover(): List<DiscoveredServer> =
        broadcastQuery(QUESTION, PORT, LISTEN_MILLIS).mapNotNull(::parseDiscoveryReply).distinctBy { it.serverId }

    private companion object {
        const val QUESTION = "who is EmbyServer?"
        const val PORT = 7359
        const val LISTEN_MILLIS = 2_500L
    }
}

internal fun parseDiscoveryReply(text: String): DiscoveredServer? = try {
    val reply = json.decodeFromString(DiscoveryReply.serializer(), text)
    DiscoveredServer(SourceKind.Emby, reply.id, reply.name, reply.address.trimEnd('/'))
} catch (_: Exception) {
    null
}

private val json = Json { ignoreUnknownKeys = true }

@Serializable
private data class DiscoveryReply(
    @SerialName("Address") val address: String,
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
)
