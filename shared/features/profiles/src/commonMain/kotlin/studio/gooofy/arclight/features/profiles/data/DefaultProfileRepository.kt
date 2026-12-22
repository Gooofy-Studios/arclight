package studio.gooofy.arclight.features.profiles.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.core.model.AuthRequest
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
        connectors[sample(server).kind].publicUsers(server.baseUrl)

    override suspend fun signIn(server: LinkableServer, profileId: String, username: String, password: String): SourceSession {
        val sample = sample(server)
        val request = AuthRequest(sample.baseUrl, username, password, sessions.deviceId(profileId))
        return connectors[sample.kind].authenticate(request)
            .copy(username = username, password = password, profileId = profileId, addresses = sample.addresses)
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

    override suspend fun canResetPin(profileId: String): Boolean = passwordProtectedSession(profileId) != null

    override suspend fun passwordMatches(profileId: String, password: String): Boolean {
        val session = passwordProtectedSession(profileId) ?: return false
        val request = AuthRequest(session.baseUrl, session.username.orEmpty(), password, sessions.deviceId(profileId))
        return try {
            val renewed = connectors[session.kind].authenticate(request)
            sessions.save(session.copy(accessToken = renewed.accessToken))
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

    private suspend fun passwordProtectedSession(profileId: String): SourceSession? =
        sessions.allSessions.filter { it.profileId == profileId && it.username != null }.firstOrNull { session ->
            try {
                connectors[session.kind].publicUsers(session.baseUrl).any { it.id == session.userId && it.hasPassword }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
        }

    private fun sample(server: LinkableServer): SourceSession = sessions.allSessions.first { it.serverKey == server.key }
}
