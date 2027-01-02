package studio.gooofy.arclight.features.trakt.data

import com.ionspin.kotlin.crypto.LibsodiumInitializer
import com.ionspin.kotlin.crypto.hash.Hash
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.storage.SecureStore
import studio.gooofy.arclight.features.trakt.domain.SignInCode
import studio.gooofy.arclight.features.trakt.domain.SignInState
import studio.gooofy.arclight.features.trakt.domain.TraktApi
import studio.gooofy.arclight.features.trakt.domain.TraktConnection
import studio.gooofy.arclight.features.trakt.domain.TraktDeviceCode
import studio.gooofy.arclight.features.trakt.domain.TraktError
import studio.gooofy.arclight.features.trakt.domain.TraktException
import studio.gooofy.arclight.features.trakt.domain.TraktSignIn
import studio.gooofy.arclight.features.trakt.domain.TraktTokens
import kotlin.io.encoding.Base64
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class DefaultTraktSignIn(
    private val app: TraktApp,
    private val api: TraktApi,
    private val accounts: TraktAccounts,
    private val states: TraktStateStore,
    private val secureStore: SecureStore,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val challenge: suspend (String) -> String = ::sha256Challenge,
    private val now: () -> Instant = Clock.System::now,
) : TraktSignIn {
    private val _state = MutableStateFlow(SignInState())
    private var waiting: Job? = null

    override val isAvailable: Boolean get() = app.isAvailable
    override val state: StateFlow<SignInState> = _state.asStateFlow()

    override suspend fun begin(): String {
        val attempt = SignInAttempt(state = randomText(), verifier = randomText() + randomText(), profileId = accounts.activeProfileId)
        secureStore.putString(ATTEMPT_KEY, Json.encodeToString(SignInAttempt.serializer(), attempt))
        _state.value = SignInState(isWorking = true)
        return URLBuilder(AUTHORIZE_URL).apply {
            parameters.append("response_type", "code")
            parameters.append("client_id", app.clientId)
            parameters.append("redirect_uri", app.redirectUri)
            parameters.append("state", attempt.state)
            parameters.append("code_challenge", challenge(attempt.verifier))
            parameters.append("code_challenge_method", "S256")
        }.buildString()
    }

    override fun beginWithCode() {
        waiting?.cancel()
        _state.value = SignInState(isWorking = true)
        val profileId = accounts.activeProfileId
        waiting = scope.launch {
            connect(profileId) {
                val device = api.deviceCode()
                _state.value = SignInState(isWorking = true, code = SignInCode(device.userCode, device.url))
                approvedTokens(device)
            }
        }
    }

    override fun finish(returnUrl: String) {
        val attempt = takeAttempt() ?: return
        val parameters = Url(returnUrl).parameters
        val code = parameters["code"]
        when {
            parameters["error"] == ACCESS_DENIED -> _state.value = SignInState()
            code == null || parameters["state"] != attempt.state -> _state.value = SignInState(error = TraktError.Unknown)
            else -> scope.launch { connect(attempt.profileId) { api.exchange(code, attempt.verifier) } }
        }
    }

    override fun cancel(error: TraktError?) {
        val wasWaiting = waiting?.isActive == true
        waiting?.cancel()
        if (takeAttempt() != null || wasWaiting) _state.value = SignInState(error = error)
    }

    override suspend fun disconnect() {
        val profileId = accounts.activeProfileId
        val connection = accounts.connection(profileId) ?: return
        accounts.disconnect(profileId)
        states.clear(profileId)
        _state.value = SignInState()
        try {
            api.revoke(connection.tokens.access)
        } catch (_: TraktException) {
        }
    }

    private suspend fun connect(profileId: String, requestTokens: suspend () -> TraktTokens) {
        _state.value = SignInState(isWorking = true)
        _state.value = try {
            val tokens = requestTokens()
            accounts.connect(profileId, connection(profileId, api.username(tokens.access), tokens))
            SignInState()
        } catch (e: TraktException) {
            SignInState(error = e.error)
        }
    }

    private suspend fun approvedTokens(device: TraktDeviceCode): TraktTokens {
        repeat((device.lifetime / device.interval).toInt()) {
            delay(device.interval)
            try {
                api.deviceTokens(device.code)?.let { return it }
            } catch (e: TraktException) {
                if (e.error !is TraktError.Busy && e.error != TraktError.Offline) throw e
            }
        }
        throw TraktException(TraktError.InvalidGrant)
    }

    private fun connection(profileId: String, username: String, tokens: TraktTokens): TraktConnection =
        accounts.connection(profileId)?.takeIf { it.username == username }?.copy(tokens = tokens)
            ?: TraktConnection(randomText(), username, tokens, now())

    private fun takeAttempt(): SignInAttempt? =
        secureStore.getString(ATTEMPT_KEY)?.let { Json.decodeFromString(SignInAttempt.serializer(), it) }?.also { secureStore.remove(ATTEMPT_KEY) }

    @OptIn(ExperimentalUuidApi::class)
    private fun randomText(): String = Uuid.random().toHexString()

    @Serializable
    private data class SignInAttempt(val state: String, val verifier: String, val profileId: String)

    private companion object {
        const val AUTHORIZE_URL = "https://auth.trakt.tv/oauth/authorize"
        const val ATTEMPT_KEY = "trakt_sign_in"
        const val ACCESS_DENIED = "access_denied"
    }
}

@OptIn(ExperimentalUnsignedTypes::class)
internal suspend fun sha256Challenge(verifier: String): String {
    if (!LibsodiumInitializer.isInitialized()) LibsodiumInitializer.initialize()
    val digest = Hash.sha256(verifier.encodeToByteArray().asUByteArray()).asByteArray()
    return Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(digest)
}
