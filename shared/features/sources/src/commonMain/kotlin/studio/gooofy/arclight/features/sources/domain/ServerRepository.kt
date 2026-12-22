package studio.gooofy.arclight.features.sources.domain

import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession

data class LocatedServer(val kind: SourceKind, val baseUrl: String, val serverId: String? = null)

interface ServerRepository {
    suspend fun addServer(server: LocatedServer, username: String, password: String): SourceSession
    suspend fun discover(): List<DiscoveredServer>
    suspend fun locate(candidates: List<String>, expected: SourceKind): LocatedServer
    fun checkNotAdded(server: LocatedServer)
    suspend fun publicUsers(server: LocatedServer): List<ServerUser>
    fun server(id: SourceId): SourceSession?
    suspend fun switchUser(id: SourceId, username: String, password: String): SourceSession
    suspend fun addAddress(id: SourceId, candidates: List<String>): SourceSession
}
