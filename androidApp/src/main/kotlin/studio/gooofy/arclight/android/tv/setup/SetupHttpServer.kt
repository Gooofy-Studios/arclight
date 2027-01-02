package studio.gooofy.arclight.android.tv.setup

import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.BindException
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore

class SetupRequest(val method: String, val path: String, val body: String)

class SetupResponse(val status: Int, val type: String = "text/plain", val body: ByteArray = ByteArray(0))

private const val TIMEOUT_MILLIS = 15_000
private const val MAX_CONNECTIONS = 8
private const val MAX_HEAD_BYTES = 8_192
private const val MAX_BODY_BYTES = 16_384
private const val HEAD_END = "\r\n\r\n"
private const val PAGE_POLICY = "default-src 'none'; script-src 'self'; style-src 'self'; connect-src 'self'; img-src data:; base-uri 'none'; form-action 'none'; frame-ancestors 'none'"

class SetupHttpServer(preferredPort: Int, private val handle: suspend (SetupRequest) -> SetupResponse) : Closeable {
    private val connections = Semaphore(MAX_CONNECTIONS)
    private val clients = ConcurrentHashMap.newKeySet<Socket>()
    private val socket = bind(preferredPort)
    val port: Int get() = socket.localPort

    fun start(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            while (isActive) {
                val client = try {
                    socket.accept()
                } catch (_: IOException) {
                    break
                }
                if (connections.tryAcquire()) launch { serve(client) }.invokeOnCompletion { finish(client) } else client.close()
            }
        }
    }

    override fun close() {
        socket.close()
        clients.forEach(Socket::close)
    }

    private fun finish(client: Socket) {
        client.close()
        clients -= client
        connections.release()
    }

    private fun bind(preferredPort: Int): ServerSocket = try {
        ServerSocket(preferredPort)
    } catch (_: BindException) {
        ServerSocket(0)
    }

    private suspend fun serve(client: Socket) {
        clients += client
        try {
            client.soTimeout = TIMEOUT_MILLIS
            val request = read(client.getInputStream().buffered())
            client.getOutputStream().write(if (request == null) SetupResponse(400) else answer(request))
        } catch (_: IOException) {
        }
    }

    private suspend fun answer(request: SetupRequest): SetupResponse = try {
        handle(request)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        SetupResponse(500)
    }

    private fun read(input: InputStream): SetupRequest? {
        val head = readHead(input)?.lines() ?: return null
        val (method, path) = head.first().split(' ').takeIf { it.size == 3 } ?: return null
        val length = head.firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }?.substringAfter(':')?.trim()?.toIntOrNull() ?: 0
        if (length !in 0..MAX_BODY_BYTES) return null
        val body = input.readExactly(length) ?: return null
        return SetupRequest(method, path.substringBefore('?'), body.decodeToString())
    }

    private fun readHead(input: InputStream): String? {
        val head = StringBuilder()
        while (!head.endsWith(HEAD_END)) {
            val byte = input.read()
            if (byte < 0 || head.length == MAX_HEAD_BYTES) return null
            head.append(byte.toChar())
        }
        return head.toString().trim()
    }

    private fun InputStream.readExactly(count: Int): ByteArray? {
        val bytes = ByteArray(count)
        var filled = 0
        while (filled < count) {
            val read = read(bytes, filled, count - filled)
            if (read < 0) return null
            filled += read
        }
        return bytes
    }

    private fun OutputStream.write(response: SetupResponse) {
        val head = listOf(
            "HTTP/1.1 ${response.status} Arclight",
            "Content-Type: ${response.type}; charset=utf-8",
            "Content-Length: ${response.body.size}",
            "Content-Security-Policy: $PAGE_POLICY",
            "Referrer-Policy: no-referrer",
            "X-Content-Type-Options: nosniff",
            "Cache-Control: no-store",
            "Connection: close",
        )
        write(head.joinToString("\r\n", postfix = HEAD_END).encodeToByteArray())
        write(response.body)
        flush()
    }
}
