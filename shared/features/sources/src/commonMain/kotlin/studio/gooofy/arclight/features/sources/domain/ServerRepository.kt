package studio.gooofy.arclight.features.sources.domain

import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession

interface ServerRepository {
    suspend fun addServer(baseUrl: String, username: String, password: String): SourceSession
    suspend fun discover(): List<DiscoveredServer>
    suspend fun reachableAddress(candidates: List<String>): String
    suspend fun checkNotAdded(baseUrl: String)
    suspend fun publicUsers(baseUrl: String): List<ServerUser>
    fun server(id: SourceId): SourceSession?
    suspend fun switchUser(id: SourceId, username: String, password: String): SourceSession
    suspend fun addAddress(id: SourceId, candidates: List<String>): SourceSession
}
