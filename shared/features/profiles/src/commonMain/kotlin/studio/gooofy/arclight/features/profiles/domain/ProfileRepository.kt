package studio.gooofy.arclight.features.profiles.domain

import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.core.model.Profile
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceSession

data class LinkableServer(val key: String, val name: String, val baseUrl: String)

interface ProfileRepository {
    val profiles: StateFlow<List<Profile>>
    val activeId: StateFlow<String>

    fun profile(id: String): Profile?
    fun newId(): String
    fun select(id: String)
    fun servers(): List<LinkableServer>
    fun links(profileId: String): Map<String, SourceSession>
    suspend fun users(server: LinkableServer): List<ServerUser>
    suspend fun signIn(server: LinkableServer, profileId: String, username: String, password: String): SourceSession
    suspend fun save(profile: Profile, links: Map<String, SourceSession?>)
    fun delete(id: String)
    suspend fun pinMatches(profile: Profile, pin: String): Boolean
    suspend fun pinHash(profileId: String, pin: String): String
    suspend fun pinResetUser(profileId: String): ServerUser?
    suspend fun passwordMatches(profileId: String, password: String): Boolean
    fun removePin(profileId: String)
}

fun interface PinHasher {
    suspend fun hash(profileId: String, pin: String): String
}

val SourceSession.serverKey: String
    get() = serverId ?: baseUrl
