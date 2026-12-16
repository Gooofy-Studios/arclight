package studio.gooofy.arclight.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

actual suspend fun broadcastQuery(message: String, port: Int, listenMillis: Long): List<String> = withContext(Dispatchers.IO) {
    try {
        DatagramSocket().use { socket ->
            socket.broadcast = true
            socket.soTimeout = RECEIVE_TIMEOUT_MILLIS
            val bytes = message.encodeToByteArray()
            socket.send(DatagramPacket(bytes, bytes.size, InetAddress.getByName(BROADCAST_ADDRESS), port))
            receiveUntil(socket, System.currentTimeMillis() + listenMillis)
        }
    } catch (_: IOException) {
        emptyList()
    }
}

private fun receiveUntil(socket: DatagramSocket, deadline: Long): List<String> {
    val replies = mutableListOf<String>()
    while (System.currentTimeMillis() < deadline) {
        val packet = DatagramPacket(ByteArray(MAX_REPLY_BYTES), MAX_REPLY_BYTES)
        try {
            socket.receive(packet)
            replies += packet.data.decodeToString(0, packet.length)
        } catch (_: SocketTimeoutException) {
        }
    }
    return replies
}

private const val BROADCAST_ADDRESS = "255.255.255.255"
