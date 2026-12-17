package studio.gooofy.arclight.features.cast.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow

interface CastChannel {
    val messages: Flow<CastMessage>

    suspend fun send(message: CastMessage)

    fun close()
}

interface CastServer : AutoCloseable {
    val port: Int
}

interface CastTransport {
    suspend fun serve(scope: CoroutineScope, onConnection: suspend (CastChannel) -> Unit): CastServer

    suspend fun connect(host: String, port: Int): CastChannel
}
