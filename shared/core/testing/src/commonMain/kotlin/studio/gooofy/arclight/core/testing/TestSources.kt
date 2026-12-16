package studio.gooofy.arclight.core.testing

import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.storage.ConnectionResolver
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SourceAccess

class TestSources(vararg sessions: SourceSession) {
    val connector = FakeSourceConnector()
    val secureStore = InMemorySecureStore()
    val sessionStore = SessionStore(secureStore).apply { sessions.forEach(::save) }
    val connectors = SourceConnectors(listOf(connector))
    val resolver = ConnectionResolver(connectors, sessionStore)
    val access = SourceAccess(connectors, resolver)
}
