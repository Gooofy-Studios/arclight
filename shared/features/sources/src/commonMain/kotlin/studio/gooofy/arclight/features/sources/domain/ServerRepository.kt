package studio.gooofy.arclight.features.sources.domain

import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.SourceSession

interface ServerRepository {
    suspend fun addServer(baseUrl: String, username: String, password: String): SourceSession
    suspend fun discover(): List<DiscoveredServer>
}
