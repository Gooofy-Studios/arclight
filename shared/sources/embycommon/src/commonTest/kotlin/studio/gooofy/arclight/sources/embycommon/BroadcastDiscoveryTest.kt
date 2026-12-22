package studio.gooofy.arclight.sources.embycommon

import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.SourceKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BroadcastDiscoveryTest {
    @Test
    fun aServerReplyIsRead() {
        val reply = """{"Address":"http://192.168.1.10:8096/","Id":"abc","Name":"Henna Server","EndpointAddress":null}"""

        assertEquals(DiscoveredServer(SourceKind.Emby, "abc", "Henna Server", "http://192.168.1.10:8096"), parseDiscoveryReply(SourceKind.Emby, reply))
    }

    @Test
    fun anythingElseIsIgnored() {
        assertNull(parseDiscoveryReply(SourceKind.Emby, "who is EmbyServer?"))
    }
}
