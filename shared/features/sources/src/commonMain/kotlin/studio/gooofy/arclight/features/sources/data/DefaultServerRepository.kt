package studio.gooofy.arclight.features.sources.data

import studio.gooofy.arclight.core.model.AuthRequest
import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.ServerDiscovery
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.features.sources.domain.ServerRepository

internal class DefaultServerRepository(
    private val connectors: SourceConnectors,
    private val sessionStore: SessionStore,
    private val discovery: ServerDiscovery,
) : ServerRepository {
    override suspend fun addServer(baseUrl: String, username: String, password: String): SourceSession {
        val profileId = sessionStore.activeProfileId
        val request = AuthRequest(baseUrl, username, password, sessionStore.deviceId(profileId))
        return connectors[SourceKind.Emby].authenticate(request)
            .copy(username = username, password = password, profileId = profileId)
            .also(sessionStore::save)
    }

    override suspend fun discover(): List<DiscoveredServer> {
        val added = sessionStore.sessions.value.mapNotNull { it.serverId }.toSet()
        return discovery.discover().filterNot { it.serverId in added }
    }
}
