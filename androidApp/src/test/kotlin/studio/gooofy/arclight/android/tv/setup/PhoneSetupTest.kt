package studio.gooofy.arclight.android.tv.setup

import java.lang.reflect.Proxy
import java.net.HttpURLConnection
import java.net.URL
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.features.account.domain.Account
import studio.gooofy.arclight.features.account.domain.AccountRepository
import studio.gooofy.arclight.features.sources.domain.LocatedServer
import studio.gooofy.arclight.features.sources.domain.ServerRepository

class PhoneSetupTest {
    private val events = mutableListOf<PhoneSetupEvent>()
    private var codes = 0
    private val session = PhoneSetupSession(OneServer, SignedOut, PlainCrypto, { it.encodeToByteArray() }, { events += it }) { "CODE${codes++}" }

    private suspend fun send(request: PhoneRequest): PhoneReply {
        val body = Json.encodeToString(SealedMessage(key = "phone", nonce = "", box = Json.encodeToString(request)))
        val response = session.handle(SetupRequest("POST", "/api", body))
        return Json.decodeFromString(Json.decodeFromString<SealedMessage>(response.body.decodeToString()).box)
    }

    @Test
    fun theWrongCodeIsRefusedAndChangesAfterTenTries() = runTest {
        repeat(9) { assertEquals("wrongCode", send(PhoneRequest("nope", "connect", "Plex")).status) }
        assertEquals("CODE0", session.code.value)
        send(PhoneRequest("nope", "connect", "Plex"))

        assertEquals("CODE1", session.code.value)
        assertEquals("wrongCode", send(PhoneRequest("CODE0", "connect", "Plex")).status)
        assertTrue(events.isEmpty())
    }

    @Test
    fun theCodeCanBeTypedInLowerCase() = runTest {
        assertEquals("ok", send(PhoneRequest(" code0", "connect", "Plex")).status)
        assertEquals(listOf(PhoneSetupEvent.LinkPlex), events)
    }

    @Test
    fun withoutANameThePhoneGetsTheServersUsers() = runTest {
        val reply = send(PhoneRequest("CODE0", "connect", "Jellyfin", address = "192.168.1.20:8096"))

        assertEquals(listOf("Alex"), reply.users)
        assertTrue(events.isEmpty())
    }

    @Test
    fun badInputIsAnswered() = runTest {
        assertEquals(400, session.handle(SetupRequest("POST", "/api", "{")).status)
        assertEquals(404, session.handle(SetupRequest("GET", "/../secret", "")).status)
        assertTrue(send(PhoneRequest("CODE0", "connect", "Jellyfin", address = "")).error != null)
        assertTrue(send(PhoneRequest("CODE0", "account", number = "123")).error != null)
    }

    @Test
    fun theServerAnswersSurvivesErrorsAndCloses() = runBlocking {
        SetupHttpServer(0) { request -> if (request.path == "/fail") error("broken") else SetupResponse(200, body = request.body.encodeToByteArray()) }.use { server ->
            server.start(this)
            assertEquals(500, connect(server.port, "/fail", "x").responseCodeOnIo())
            assertEquals(400, connect(server.port, "/", "x".repeat(20_000)).responseCodeOnIo())
            val echo = connect(server.port, "/", "héllo")
            assertEquals(200, echo.responseCodeOnIo())
            assertContentEquals("héllo".encodeToByteArray(), echo.inputStream.readBytes())
        }
    }

    private suspend fun connect(port: Int, path: String, body: String): HttpURLConnection = withContext(Dispatchers.IO) {
        (URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection).apply {
            doOutput = true
            outputStream.use { it.write(body.encodeToByteArray()) }
        }
    }

    private suspend fun HttpURLConnection.responseCodeOnIo(): Int = withContext(Dispatchers.IO) { responseCode }
}

private object PlainCrypto : SetupCrypto {
    override val publicKey = "tv"
    override fun open(message: SealedMessage): String = message.box
    override fun seal(text: String, recipientKey: String) = SealedMessage(nonce = "", box = text)
}

private object OneServer : ServerRepository by unused() {
    override suspend fun locate(candidates: List<String>, expected: SourceKind) = LocatedServer(expected, candidates.first())
    override fun checkNotAdded(server: LocatedServer) = Unit
    override suspend fun publicUsers(server: LocatedServer) = listOf(ServerUser("1", "Alex", hasPassword = true))
}

private object SignedOut : AccountRepository by unused() {
    override val isAvailable = true
    override val account = MutableStateFlow<Account?>(null)
}

private inline fun <reified T> unused(): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ -> error("${method.name} is not used here") } as T
