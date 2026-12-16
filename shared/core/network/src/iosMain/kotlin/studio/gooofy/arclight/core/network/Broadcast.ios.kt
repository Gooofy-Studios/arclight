package studio.gooofy.arclight.core.network

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.MemScope
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.cinterop.IntVar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.posix.AF_INET
import platform.posix.SOCK_DGRAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_BROADCAST
import platform.posix.SO_RCVTIMEO
import platform.posix.close
import platform.posix.recv
import platform.posix.sendto
import platform.posix.setsockopt
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.timeval
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

@OptIn(ExperimentalForeignApi::class)
actual suspend fun broadcastQuery(message: String, port: Int, listenMillis: Long): List<String> = withContext(Dispatchers.IO) {
    val fd = socket(AF_INET, SOCK_DGRAM, 0)
    if (fd < 0) return@withContext emptyList()
    try {
        memScoped {
            enableBroadcast(fd)
            send(fd, message, port)
            receiveUntil(fd, TimeSource.Monotonic.markNow() + listenMillis.milliseconds)
        }
    } finally {
        close(fd)
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun MemScope.enableBroadcast(fd: Int) {
    val on = alloc<IntVar>().apply { value = 1 }
    setsockopt(fd, SOL_SOCKET, SO_BROADCAST, on.ptr, sizeOf<IntVar>().convert())
    val timeout = alloc<timeval>().apply {
        tv_sec = 0
        tv_usec = RECEIVE_TIMEOUT_MILLIS * 1_000
    }
    setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, timeout.ptr, sizeOf<timeval>().convert())
}

@OptIn(ExperimentalForeignApi::class)
private fun MemScope.send(fd: Int, message: String, port: Int) {
    val address = alloc<sockaddr_in>().apply {
        sin_family = AF_INET.convert()
        sin_port = networkOrder(port)
        sin_addr.s_addr = BROADCAST_ADDRESS
    }
    val bytes = message.encodeToByteArray()
    bytes.usePinned { sendto(fd, it.addressOf(0), bytes.size.convert(), 0, address.ptr.reinterpret(), sizeOf<sockaddr_in>().convert()) }
}

@OptIn(ExperimentalForeignApi::class)
private fun receiveUntil(fd: Int, deadline: TimeSource.Monotonic.ValueTimeMark): List<String> {
    val replies = mutableListOf<String>()
    val buffer = ByteArray(MAX_REPLY_BYTES)
    while (deadline.hasNotPassedNow()) {
        val length = buffer.usePinned { recv(fd, it.addressOf(0), buffer.size.convert(), 0) }
        if (length > 0) replies += buffer.decodeToString(0, length.toInt())
    }
    return replies
}

private fun networkOrder(port: Int): UShort = (((port and 0xFF) shl 8) or ((port shr 8) and 0xFF)).toUShort()

private const val BROADCAST_ADDRESS = 0xFFFFFFFFu
