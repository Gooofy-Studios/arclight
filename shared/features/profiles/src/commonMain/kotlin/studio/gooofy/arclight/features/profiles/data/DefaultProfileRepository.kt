package studio.gooofy.arclight.features.profiles.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.core.model.Profile
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.storage.ActiveProfile
import studio.gooofy.arclight.core.storage.ProfileStore
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SyncedSecrets
import studio.gooofy.arclight.features.profiles.domain.LinkableServer
import studio.gooofy.arclight.features.profiles.domain.PinHasher
import studio.gooofy.arclight.features.profiles.domain.ProfileRepository
import studio.gooofy.arclight.features.profiles.domain.serverKey

internal class DefaultProfileRepository(
    private val store: ProfileStore,
    private val sessions: SessionStore,
    private val active: ActiveProfile,
    private val connectors: SourceConnectors,
    private val secrets: SyncedSecrets,
    private val hasher: PinHasher,
) : ProfileRepository {
    override val profiles: StateFlow<List<Profile>> = store.profiles
    override val activeId: StateFlow<String> = store.activeId

    override fun profile(id: String): Profile? = store.profile(id)

    override fun newId(): String = store.newId()

    override fun select(id: String) = active.select(id)

    override fun servers(): List<LinkableServer> =
        sessions.allSessions.distinctBy { it.serverKey }.map { LinkableServer(it.serverKey, it.name, it.baseUrl) }

    override fun links(profileId: String): Map<String, SourceSession> =
        sessions.allSessions.filter { it.profileId == profileId }.associateBy { it.serverKey }

    override suspend fun users(server: LinkableServer): List<ServerUser> =
        sample(server).let { connectors[it.kind].users(it) }

    override suspend fun signIn(server: LinkableServer, profileId: String, username: String, password: String): SourceSession {
        val sample = sample(server)
        return connectors[sample.kind].signIn(sample, username, password, sessions.deviceId(profileId))
            .copy(username = username, password = password, profileId = profileId, addresses = sample.addresses, removedAddresses = sample.removedAddresses)
    }

    override suspend fun save(profile: Profile, links: Map<String, SourceSession?>) {
        store.save(profile)
        val current = links(profile.id)
        links.forEach { (key, session) ->
            val linked = current[key]
            when {
                session == null -> linked?.let(sessions::remove)
                linked == null -> sessions.save(session)
                else -> sessions.replace(linked, session)
            }
        }
        active.refresh()
    }

    override fun delete(id: String) {
        sessions.allSessions.filter { it.profileId == id }.forEach(sessions::remove)
        secrets.removeProfile(id)
        store.remove(id)
        active.refresh()
    }

    override suspend fun pinMatches(profile: Profile, pin: String): Boolean = profile.pinHash == pinHash(profile.id, pin)

    override suspend fun pinHash(profileId: String, pin: String): String = hasher.hash(profileId, pin)

    override suspend fun pinResetUser(profileId: String): ServerUser? = protectedLink(profileId)?.user

    override suspend fun passwordMatches(profileId: String, password: String): Boolean {
        val session = protectedLink(profileId)?.session ?: return false
        return try {
            val renewed = connectors[session.kind].signIn(session, session.username.orEmpty(), password, sessions.deviceId(profileId))
            sessions.save(session.copy(accessToken = renewed.accessToken, accountToken = renewed.accountToken))
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    override fun removePin(profileId: String) {
        store.profile(profileId)?.let { store.save(it.copy(pinHash = null)) }
    }

    private suspend fun protectedLink(profileId: String): ProtectedLink? =
        sessions.allSessions.filter { it.profileId == profileId && it.username != null }.firstNotNullOfOrNull { session ->
            try {
                connectors[session.kind].users(session).firstOrNull { it.id == session.userId && it.hasPassword }?.let { ProtectedLink(session, it) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

    private fun sample(server: LinkableServer): SourceSession = sessions.allSessions.first { it.serverKey == server.key }
}

private class ProtectedLink(val session: SourceSession, val user: ServerUser)
