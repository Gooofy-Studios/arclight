package studio.gooofy.arclight.features.sources.data

import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.AuthRequest
import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.ServerDiscovery
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.features.sources.domain.LocatedServer
import studio.gooofy.arclight.features.sources.domain.ServerRepository

internal class DefaultServerRepository(
    private val connectors: SourceConnectors,
    private val sessionStore: SessionStore,
    private val allowsOtherUsersOfAddedServers: Boolean = false,
    private val discovery: ServerDiscovery,
) : ServerRepository {
    override suspend fun addServer(server: LocatedServer, username: String, password: String): SourceSession {
        val profileId = sessionStore.activeProfileId
        val request = AuthRequest(server.baseUrl, username, password, sessionStore.deviceId(profileId))
        val session = connectors[server.kind].authenticate(request)
            .copy(username = username, password = password, profileId = profileId)
        refuseIfAdded(session.serverId, session.userId)
        return session.also(sessionStore::save)
    }

    override fun checkNotAdded(server: LocatedServer) {
        if (!allowsOtherUsersOfAddedServers) refuseIfAdded(server.serverId, userId = null)
    }

    private fun refuseIfAdded(serverId: String?, userId: String?) {
        if (serverId == null) return
        val isAdded = sessionStore.sessions.value.any { it.serverId == serverId && (!allowsOtherUsersOfAddedServers || it.userId == userId) }
        if (isAdded) throw AppException(AppError.AlreadyAdded)
    }

    override suspend fun discover(): List<DiscoveredServer> {
        val added = sessionStore.sessions.value.mapNotNull { it.serverId }.toSet()
        return discovery.discover().filterNot { !allowsOtherUsersOfAddedServers && it.serverId in added }
    }

    override suspend fun locate(candidates: List<String>, expected: SourceKind): LocatedServer {
        candidates.forEach { address ->
            connectors.identify(address)?.let { return LocatedServer(it.kind, address, it.serverId) }
        }
        return LocatedServer(expected, candidates.last())
    }

    override suspend fun publicUsers(server: LocatedServer): List<ServerUser> = connectors[server.kind].publicUsers(server.baseUrl)

    override fun server(id: SourceId): SourceSession? = sessionStore.sessions.value.firstOrNull { it.sourceId == id }

    override suspend fun switchUser(id: SourceId, username: String, password: String): SourceSession {
        val current = sessionStore.session(id)
        val request = AuthRequest(current.baseUrl, username, password, sessionStore.deviceId(current.profileId))
        val switched = connectors[current.kind].authenticate(request).copy(
            username = username,
            password = password,
            profileId = current.profileId,
            addresses = (current.addresses + current.baseUrl).distinct(),
        )
        sessionStore.replace(current, switched)
        return switched
    }

    override suspend fun addAddress(id: SourceId, candidates: List<String>): SourceSession {
        val current = sessionStore.session(id)
        val address = candidates.firstOrNull { answersAsServer(current, it) } ?: throw AppException(AppError.Unreachable)
        sessionStore.allSessions
            .filter { it.serverKey == current.serverKey && address !in it.addresses }
            .forEach { sessionStore.save(it.copy(addresses = it.addresses + address)) }
        return sessionStore.session(id)
    }

    private suspend fun answersAsServer(session: SourceSession, address: String): Boolean {
        val probe = connectors[session.kind].probe(address) ?: return false
        return session.serverId == null || probe.serverId == session.serverId
    }
}

private val SourceSession.serverKey: String
    get() = serverId ?: baseUrl

