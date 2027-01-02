package studio.gooofy.arclight.android.tv.setup

import java.security.SecureRandom
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.features.account.domain.AccountException
import studio.gooofy.arclight.features.account.domain.AccountNumber
import studio.gooofy.arclight.features.account.domain.AccountRepository
import studio.gooofy.arclight.features.account.presentation.text
import studio.gooofy.arclight.features.sources.domain.ServerRepository
import studio.gooofy.arclight.features.sources.domain.ServerSignIn
import studio.gooofy.arclight.features.sources.domain.signIn
import studio.gooofy.arclight.features.sources.presentation.ServerAddressInput

enum class PhoneSetupEvent { ServerAdded, LinkPlex }

@Serializable
data class PhoneRequest(
    val code: String,
    val action: String,
    val kind: String = "",
    val address: String = "",
    val username: String = "",
    val password: String = "",
    val number: String = "",
)

@Serializable
data class PhoneReply(
    val status: String = "ok",
    val error: String? = null,
    val found: List<PhoneServer> = emptyList(),
    val offersAccount: Boolean = false,
    val users: List<String> = emptyList(),
    val added: String? = null,
)

@Serializable
data class PhoneServer(val kind: String, val name: String, val address: String)

private const val WRONG_CODE = "wrongCode"
private const val CODE_LENGTH = 6
private const val CODE_ALPHABET = "23456789ABCDEFGHJKMNPQRSTVWXYZ"
private const val MAX_WRONG_CODES = 10

class PhoneSetupSession(
    private val servers: ServerRepository,
    private val accounts: AccountRepository,
    private val crypto: SetupCrypto,
    private val asset: (String) -> ByteArray,
    private val onEvent: (PhoneSetupEvent) -> Unit,
    private val newCode: () -> String = ::randomCode,
) {
    private val _code = MutableStateFlow(newCode())
    private val turn = Mutex()
    private var wrongCodes = 0
    val code: StateFlow<String> = _code.asStateFlow()

    suspend fun handle(request: SetupRequest): SetupResponse = when (request.method to request.path) {
        "GET" to "/" -> SetupResponse(200, "text/html", page())
        "GET" to "/setup.css" -> SetupResponse(200, "text/css", asset("setup.css"))
        "GET" to "/setup.js" -> SetupResponse(200, "text/javascript", asset("setup.js"))
        "GET" to "/nacl.js" -> SetupResponse(200, "text/javascript", asset("nacl.js"))
        "POST" to "/api" -> answer(request.body)
        else -> SetupResponse(404)
    }

    private fun page(): ByteArray = asset("index.html").decodeToString().replace("{{key}}", crypto.publicKey).encodeToByteArray()

    private suspend fun answer(body: String): SetupResponse {
        val message = decode<SealedMessage>(body) ?: return SetupResponse(400)
        val request = crypto.open(message)?.let { decode<PhoneRequest>(it) } ?: return SetupResponse(400)
        val reply = turn.withLock { if (accepts(request.code)) reply(request) else PhoneReply(WRONG_CODE) }
        return SetupResponse(200, "application/json", Json.encodeToString(crypto.seal(Json.encodeToString(reply), message.key)).encodeToByteArray())
    }

    private fun accepts(typed: String): Boolean {
        if (typed.filter(Char::isLetterOrDigit).equals(_code.value, ignoreCase = true)) {
            wrongCodes = 0
            return true
        }
        if (++wrongCodes == MAX_WRONG_CODES) {
            wrongCodes = 0
            _code.value = newCode()
        }
        return false
    }

    private suspend fun reply(request: PhoneRequest): PhoneReply = try {
        when (request.action) {
            "start" -> PhoneReply(found = servers.discover().map { PhoneServer(it.kind.name, it.name, it.address) }, offersAccount = accounts.isAvailable && accounts.account.value == null)
            "connect" -> connect(request)
            "account" -> signIn(request.number)
            else -> PhoneReply(error = "Reload this page and try again.")
        }
    } catch (e: AppException) {
        PhoneReply(error = e.error.userMessage)
    } catch (e: AccountException) {
        PhoneReply(error = e.error.text)
    }

    private suspend fun connect(request: PhoneRequest): PhoneReply {
        val kind = SourceKind.entries.firstOrNull { it.name == request.kind } ?: return PhoneReply(error = "Choose a server type first.")
        if (kind.linksAccount) {
            onEvent(PhoneSetupEvent.LinkPlex)
            return PhoneReply()
        }
        val address = ServerAddressInput().withAddress(request.address)
        if (!address.isComplete) return PhoneReply(error = "Enter your server's address.")
        return when (val result = servers.signIn(address.candidates, kind, request.username, request.password)) {
            is ServerSignIn.PickUser -> PhoneReply(users = result.users.map { it.name })
            is ServerSignIn.Added -> {
                onEvent(PhoneSetupEvent.ServerAdded)
                PhoneReply(added = result.server.name)
            }
        }
    }

    private suspend fun signIn(text: String): PhoneReply {
        val number = AccountNumber.parse(text) ?: return PhoneReply(error = "An account number has ${AccountNumber.LENGTH} letters and digits. Check it and try again.")
        accounts.signIn(number)
        return PhoneReply()
    }

    private inline fun <reified T> decode(text: String): T? = try {
        Json.decodeFromString<T>(text)
    } catch (_: IllegalArgumentException) {
        null
    }
}

private fun randomCode(): String {
    val random = SecureRandom()
    return List(CODE_LENGTH) { CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)] }.joinToString("")
}
