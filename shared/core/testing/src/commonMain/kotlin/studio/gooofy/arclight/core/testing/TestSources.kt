package studio.gooofy.arclight.core.testing

import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.LocalSubnet
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.storage.ActiveProfile
import studio.gooofy.arclight.core.storage.ConnectionResolver
import studio.gooofy.arclight.core.storage.ProfileStore
import studio.gooofy.arclight.core.storage.ServerNetwork
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.core.storage.SyncedSecrets

class TestSources(vararg sessions: SourceSession) {
    val connector = FakeSourceConnector()
    val jellyfin = FakeSourceConnector(SourceKind.Jellyfin)
    val plex = FakeSourceConnector(SourceKind.Plex)
    val linking = FakeAccountLinking()
    val secureStore = InMemorySecureStore()
    val profiles = ProfileStore(InMemoryPreferenceStore())
    val sessionStore = SessionStore(secureStore, profiles).apply { sessions.forEach(::save) }
    val activeProfile = ActiveProfile(profiles, sessionStore) { emptyList() }
    val secrets = SyncedSecrets(secureStore)
    val connectors = SourceConnectors(listOf(connector, jellyfin, plex))
    var discovered = emptyList<DiscoveredServer>()
    var localSubnet: LocalSubnet? = null
    val localPreferences = InMemoryPreferenceStore()
    val serverNetwork = ServerNetwork({ discovered }, { localSubnet }, localPreferences)
    val resolver = ConnectionResolver(connectors, sessionStore, serverNetwork)
    val access = SourceAccess(connectors, resolver)
}
