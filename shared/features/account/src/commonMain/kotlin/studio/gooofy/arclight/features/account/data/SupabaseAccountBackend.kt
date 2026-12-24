package studio.gooofy.arclight.features.account.data

import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.supabase.SupabaseClient
import io.supabase.auth.Auth
import io.supabase.auth.auth
import io.supabase.auth.exception.AuthErrorCode
import io.supabase.auth.exception.AuthRestException
import io.supabase.auth.providers.builtin.Email
import io.supabase.createSupabaseClient
import io.supabase.exceptions.RestException
import io.supabase.functions.Functions
import io.supabase.functions.functions
import io.supabase.postgrest.Postgrest
import io.supabase.realtime.Realtime
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.gooofy.arclight.core.network.platformHttpEngine
import studio.gooofy.arclight.core.storage.SecureStore
import studio.gooofy.arclight.features.account.domain.AccountBackend
import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountException
import studio.gooofy.arclight.features.account.domain.AccountKeys
import studio.gooofy.arclight.features.account.domain.CreateResult
import kotlin.time.Duration

data class AccountServer(val url: String, val key: String) {
    companion object {
        fun of(project: String, key: String): AccountServer? =
            AccountServer("https://$project.supabase.co", key).takeIf { project.isNotBlank() && key.isNotBlank() }
    }
}

fun supabaseClient(server: AccountServer, store: SecureStore): SupabaseClient = createSupabaseClient(server.url, server.key) {
    httpEngine = platformHttpEngine().create()
    install(Auth) { sessionManager = SecureSessionManager(store) }
    install(Functions)
    install(Postgrest)
    install(Realtime) { disconnectOnEmptyChannelsAfter = Duration.ZERO }
}

class SupabaseAccountBackend(private val client: SupabaseClient) : AccountBackend {

    override suspend fun create(keys: AccountKeys, customerId: String?): CreateResult = mapErrors {
        try {
            client.functions(CREATE_ACCOUNT) {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("email", keys.email); put("password", keys.loginKey); put("customer", customerId) }.toString())
            }
            CreateResult.Created
        } catch (e: RestException) {
            when (e.statusCode) {
                HttpStatusCode.Conflict.value -> CreateResult.AlreadyExists
                HttpStatusCode.PaymentRequired.value -> throw AccountException(AccountError.NeedsPro, e)
                HttpStatusCode.Forbidden.value -> throw AccountException(AccountError.PurchaseInUse, e)
                HttpStatusCode.TooManyRequests.value -> throw AccountException(AccountError.TooManyAttempts, e)
                else -> throw e
            }
        }
    }

    override suspend fun signIn(keys: AccountKeys): String = mapErrors {
        client.auth.signInWith(Email) {
            email = keys.email
            password = keys.loginKey
        }
        client.auth.currentUserOrNull()?.id ?: throw AccountException(AccountError.Unknown)
    }

    override suspend fun isSessionValid(): Boolean = mapErrors {
        client.auth.awaitInitialization()
        if (client.auth.currentSessionOrNull() == null) return@mapErrors false
        try {
            client.auth.retrieveUserForCurrentSession()
            true
        } catch (_: RestException) {
            false
        }
    }

    override suspend fun signOut() {
        runCatching { client.auth.signOut() }.onFailure { if (it is CancellationException) throw it }
    }

    override suspend fun delete() = mapErrors {
        client.functions(DELETE_ACCOUNT)
        client.auth.clearSession()
    }

    private suspend fun <T> mapErrors(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: AccountException) {
        throw e
    } catch (e: AuthRestException) {
        throw AccountException(if (e.errorCode == AuthErrorCode.InvalidCredentials) AccountError.NotFound else AccountError.Unknown, e)
    } catch (e: IOException) {
        throw AccountException(AccountError.Network, e)
    } catch (e: Exception) {
        throw AccountException(AccountError.Unknown, e)
    }

    private companion object {
        const val CREATE_ACCOUNT = "create-account"
        const val DELETE_ACCOUNT = "delete-account"
    }
}
