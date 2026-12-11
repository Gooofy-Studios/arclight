package studio.gooofy.arclight.core.storage

import studio.gooofy.arclight.core.model.SourceConnector
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession

class SourceAccess(
    private val connectors: SourceConnectors,
    private val sessionStore: SessionStore,
) {
    suspend fun <T> withSource(sourceId: SourceId, block: suspend SourceConnector.(SourceSession) -> T): T {
        val session = sessionStore.session(sourceId)
        return connectors[session.kind].block(session)
    }
}
