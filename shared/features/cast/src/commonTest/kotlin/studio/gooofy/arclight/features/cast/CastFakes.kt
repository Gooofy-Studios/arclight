package studio.gooofy.arclight.features.cast

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import studio.gooofy.arclight.features.cast.domain.AdvertisedDevice
import studio.gooofy.arclight.features.cast.domain.CastChannel
import studio.gooofy.arclight.features.cast.domain.CastMessage
import studio.gooofy.arclight.features.cast.domain.CastServer
import studio.gooofy.arclight.features.cast.domain.CastTransport
import studio.gooofy.arclight.features.cast.domain.NearbyDevice
import studio.gooofy.arclight.features.cast.domain.NearbyNetwork

class MemoryChannel(private val incoming: Channel<CastMessage>, private val outgoing: Channel<CastMessage>) : CastChannel {
    override val messages: Flow<CastMessage> = incoming.receiveAsFlow()

    override suspend fun send(message: CastMessage) {
        outgoing.trySend(message)
    }

    override fun close() {
        incoming.close()
        outgoing.close()
    }

    suspend fun receive(): CastMessage = incoming.receive()

    val isOpen: Boolean get() = !incoming.isClosedForSend
}

fun channelPair(): Pair<MemoryChannel, MemoryChannel> {
    val toHost = Channel<CastMessage>(Channel.UNLIMITED)
    val toSender = Channel<CastMessage>(Channel.UNLIMITED)
    return MemoryChannel(toSender, toHost) to MemoryChannel(toHost, toSender)
}

class FakeTransport : CastTransport {
    private var scope: CoroutineScope? = null
    private var onConnection: (suspend (CastChannel) -> Unit)? = null

    override suspend fun serve(scope: CoroutineScope, onConnection: suspend (CastChannel) -> Unit): CastServer {
        this.scope = scope
        this.onConnection = onConnection
        return object : CastServer {
            override val port = PORT

            override fun close() = Unit
        }
    }

    override suspend fun connect(host: String, port: Int): CastChannel = channelPair().first

    fun connectSender(): MemoryChannel {
        val (sender, host) = channelPair()
        scope!!.launch { onConnection!!(host) }
        return sender
    }

    companion object {
        const val PORT = 50_123
    }
}

class FakeNearbyNetwork : NearbyNetwork {
    val advertised = mutableListOf<AdvertisedDevice>()
    val devices = MutableStateFlow(emptyList<NearbyDevice>())

    override fun advertise(device: AdvertisedDevice): AutoCloseable {
        advertised += device
        return AutoCloseable { advertised -= device }
    }

    override fun browse(): Flow<List<NearbyDevice>> = devices
}
