package studio.gooofy.arclight.features.cast.data

import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.InetSocketAddress
import io.ktor.network.sockets.Socket
import io.ktor.network.sockets.aSocket
import io.ktor.network.sockets.openReadChannel
import io.ktor.network.sockets.openWriteChannel
import io.ktor.utils.io.readLine
import io.ktor.utils.io.writeStringUtf8
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import studio.gooofy.arclight.features.cast.domain.CastChannel
import studio.gooofy.arclight.features.cast.domain.CastMessage
import studio.gooofy.arclight.features.cast.domain.CastServer
import studio.gooofy.arclight.features.cast.domain.CastTransport
import studio.gooofy.arclight.features.cast.domain.decodeCastMessage
import studio.gooofy.arclight.features.cast.domain.encoded
import kotlin.time.Duration.Companion.seconds

internal class TcpCastTransport : CastTransport {
    private val selector = SelectorManager(Dispatchers.IO)

    override suspend fun serve(scope: CoroutineScope, onConnection: suspend (CastChannel) -> Unit): CastServer {
        val server = aSocket(selector).tcp().bind(hostname = ANY_HOST, port = 0)
        val accepting = scope.launch {
            while (isActive) {
                val socket = server.accept()
                launch { onConnection(SocketCastChannel(socket)) }
            }
        }
        return object : CastServer {
            override val port: Int = (server.localAddress as InetSocketAddress).port

            override fun close() {
                accepting.cancel()
                server.close()
            }
        }
    }

    override suspend fun connect(host: String, port: Int): CastChannel =
        withContext(Dispatchers.IO) {
            withTimeout(CONNECT_TIMEOUT) { SocketCastChannel(aSocket(selector).tcp().connect(host, port)) }
        }
}

private class SocketCastChannel(private val socket: Socket) : CastChannel {
    private val reader = socket.openReadChannel()
    private val writer = socket.openWriteChannel(autoFlush = true)
    private val writing = Mutex()

    override val messages: Flow<CastMessage> = flow {
        while (true) {
            val line = reader.readLine() ?: break
            decodeCastMessage(line)?.let { emit(it) }
        }
    }.catch { if (it is CancellationException) throw it }

    override suspend fun send(message: CastMessage) {
        try {
            writing.withLock { writer.writeStringUtf8(message.encoded() + "\n") }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            close()
        }
    }

    override fun close() = socket.close()
}

private const val ANY_HOST = "0.0.0.0"
private val CONNECT_TIMEOUT = 5.seconds
