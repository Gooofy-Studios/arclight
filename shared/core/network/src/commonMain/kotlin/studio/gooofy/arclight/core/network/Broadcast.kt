package studio.gooofy.arclight.core.network

expect suspend fun broadcastQuery(message: String, port: Int, listenMillis: Long): List<String>

internal const val RECEIVE_TIMEOUT_MILLIS = 250
internal const val MAX_REPLY_BYTES = 4096
