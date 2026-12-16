package studio.gooofy.arclight.features.account.data

import io.supabase.auth.SessionManager
import io.supabase.auth.exception.NoSessionFoundException
import io.supabase.auth.user.UserSession
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.storage.SecureStore

class SecureSessionManager(private val store: SecureStore) : SessionManager {
    override suspend fun saveSession(session: UserSession) = store.putString(KEY, Json.encodeToString(UserSession.serializer(), session))

    override suspend fun loadSession(): UserSession =
        store.getString(KEY)?.let { Json.decodeFromString(UserSession.serializer(), it) } ?: throw NoSessionFoundException()

    override suspend fun deleteSession() = store.remove(KEY)

    private companion object {
        const val KEY = "account_session"
    }
}
