package studio.gooofy.arclight.core.storage

import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.SourceConnector
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession

class SourceAccess(
    private val connectors: SourceConnectors,
    private val resolver: ConnectionResolver,
) {
    suspend fun <T> withSource(sourceId: SourceId, block: suspend SourceConnector.(SourceSession) -> T): T {
        val session = resolver.connected(sourceId)
        val connector = connectors[session.kind]
        return try {
            connector.block(session)
        } catch (e: AppException) {
            if (e.error != AppError.Unreachable) throw e
            val moved = resolver.reconnect(sourceId) ?: throw e
            connector.block(moved)
        }
    }

    fun recheck() = resolver.recheck()
}
