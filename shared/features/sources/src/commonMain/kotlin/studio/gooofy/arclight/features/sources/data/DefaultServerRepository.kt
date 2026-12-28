package studio.gooofy.arclight.features.sources.data

import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.AccountLinking
import studio.gooofy.arclight.core.model.AuthRequest
import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.LinkCode
import studio.gooofy.arclight.core.model.LinkedServer
import studio.gooofy.arclight.core.model.NEW_SERVER_PROBE_TIMEOUT
import studio.gooofy.arclight.core.model.ServerDiscovery
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.features.sources.domain.LinkedAccount
import studio.gooofy.arclight.features.sources.domain.LocatedServer
import studio.gooofy.arclight.features.sources.domain.ServerRepository

internal class DefaultServerRepository(
    private val connectors: SourceConnectors,
    private val sessionStore: SessionStore,
    private val allowsOtherUsersOfAddedServers: Boolean = false,
    private val discovery: ServerDiscovery,
    private val linking: AccountLinking,
) : ServerRepository {
    override val linkUrl: String get() = linking.linkUrl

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

    override suspend fun locate(candidates: List<String>, expected: SourceKind): LocatedServer =
        candidates.firstAnswer { address -> connectors.identify(address)?.let { LocatedServer(it.kind, address, it.serverId) } }
            ?: LocatedServer(expected, candidates.last())

    override suspend fun publicUsers(server: LocatedServer): List<ServerUser> = connectors[server.kind].publicUsers(server.baseUrl)

    override suspend fun users(id: SourceId): List<ServerUser> = sessionStore.session(id).let { connectors[it.kind].users(it) }

    override suspend fun requestLinkCode(): LinkCode = linking.requestCode(sessionStore.deviceId(sessionStore.activeProfileId))

    override suspend fun linkedAccount(code: LinkCode): LinkedAccount? {
        val deviceId = sessionStore.deviceId(sessionStore.activeProfileId)
        val token = linking.token(code, deviceId) ?: return null
        return LinkedAccount(token, linking.servers(token, deviceId))
    }

    override suspend fun addLinkedServer(account: LinkedAccount, server: LinkedServer): SourceSession {
        val profileId = sessionStore.activeProfileId
        val request = AuthRequest(baseUrl = "", username = "", password = "", sessionStore.deviceId(profileId), account.token, server.serverId)
        checkNotAdded(LocatedServer(SourceKind.Plex, request.baseUrl, server.serverId))
        val session = connectors[SourceKind.Plex].authenticate(request).copy(profileId = profileId)
        refuseIfAdded(session.serverId, session.userId)
        return session.also(sessionStore::save)
    }

    override fun server(id: SourceId): SourceSession? = sessionStore.sessions.value.firstOrNull { it.sourceId == id }

    override suspend fun switchUser(id: SourceId, username: String, password: String): SourceSession {
        val current = sessionStore.session(id)
        val switched = connectors[current.kind].signIn(current, username, password, sessionStore.deviceId(current.profileId)).copy(
            username = username,
            password = password,
            profileId = current.profileId,
            addresses = (current.addresses + current.baseUrl).distinct(),
            removedAddresses = current.removedAddresses,
        )
        sessionStore.replace(current, switched)
        return switched
    }

    override suspend fun addAddress(id: SourceId, candidates: List<String>): SourceSession {
        val current = sessionStore.session(id)
        val address = candidates.firstAnswer { it.takeIf { answersAsServer(current, it) } } ?: throw AppException(AppError.Unreachable)
        sessionStore.allSessions
            .filter { it.serverKey == current.serverKey && address !in it.addresses }
            .forEach { sessionStore.save(it.copy(addresses = it.addresses + address, removedAddresses = it.removedAddresses - address)) }
        return sessionStore.session(id)
    }

    override fun removeAddress(id: SourceId, address: String): SourceSession {
        val current = sessionStore.session(id)
        sessionStore.allSessions
            .filter { it.serverKey == current.serverKey }
            .forEach { sessionStore.save(it.without(address)) }
        return sessionStore.session(id)
    }

    private suspend fun answersAsServer(session: SourceSession, address: String): Boolean {
        val probe = connectors[session.kind].probe(address, NEW_SERVER_PROBE_TIMEOUT) ?: return false
        return session.serverId == null || probe.serverId == session.serverId
    }
}

private suspend fun <T : Any> List<String>.firstAnswer(ask: suspend (String) -> T?): T? = coroutineScope {
    map { address -> async { ask(address) } }
        .firstNotNullOfOrNull { it.await() }
        .also { coroutineContext.cancelChildren() }
}

private fun SourceSession.without(address: String): SourceSession {
    val remaining = (listOf(baseUrl) + addresses).distinct() - address
    if (remaining.isEmpty()) return this
    return copy(baseUrl = remaining.first(), addresses = remaining, removedAddresses = (removedAddresses + address).distinct())
}

private val SourceSession.serverKey: String
    get() = serverId ?: baseUrl

