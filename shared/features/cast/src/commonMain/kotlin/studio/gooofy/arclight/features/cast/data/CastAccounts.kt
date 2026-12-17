package studio.gooofy.arclight.features.cast.data

import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.AuthRequest
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.features.cast.domain.CastAccount
import studio.gooofy.arclight.features.cast.domain.CastMessage

internal sealed interface CastAccess {
    data object UnknownServer : CastAccess
    data class Differs(val userName: String) : CastAccess
    data class Granted(val sourceId: SourceId, val savesHistory: Boolean = true) : CastAccess
    data class NeedsSignIn(val server: SourceSession) : CastAccess
}

internal class CastAccounts(private val sessions: SessionStore, private val connectors: SourceConnectors) {
    fun access(play: CastMessage.Play): CastAccess {
        val known = sessions.allSessions.filter { it.serverId == play.serverId }
        if (known.isEmpty()) return CastAccess.UnknownServer
        val active = sessions.sessions.value.firstOrNull { it.serverId == play.serverId }
        if (active != null && (play.userId.isEmpty() || active.userId == play.userId)) return CastAccess.Granted(active.sourceId)
        sessions.guestOf(play.serverId, play.userId)?.let { return CastAccess.Granted(it) }
        known.firstOrNull { it.userId == play.userId }?.let { return CastAccess.Granted(sessions.guest(it)) }
        val own = active ?: known.first()
        return when (play.account) {
            CastAccount.Match -> CastAccess.Differs(own.username ?: OTHER_ACCOUNT)
            CastAccount.Unsaved -> CastAccess.Granted(active?.sourceId ?: sessions.guest(own), savesHistory = false)
            CastAccount.SignIn -> CastAccess.NeedsSignIn(own)
        }
    }

    suspend fun user(server: SourceSession, userId: String): ServerUser? = try {
        connectors[server.kind].publicUsers(server.baseUrl).firstOrNull { it.id == userId }
    } catch (_: AppException) {
        null
    }

    suspend fun signIn(server: SourceSession, userName: String, password: String): SourceId {
        val request = AuthRequest(server.baseUrl, userName, password, "${sessions.deviceId}$GUEST_DEVICE_SUFFIX")
        val session = connectors[server.kind].authenticate(request)
        return sessions.guest(session.copy(serverId = server.serverId, addresses = server.addresses, username = userName))
    }

    private companion object {
        const val OTHER_ACCOUNT = "another account"
        const val GUEST_DEVICE_SUFFIX = "-cast"
    }
}
