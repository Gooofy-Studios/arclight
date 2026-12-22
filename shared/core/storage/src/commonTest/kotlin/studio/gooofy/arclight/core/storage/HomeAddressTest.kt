package studio.gooofy.arclight.core.storage

import studio.gooofy.arclight.core.model.isHomeAddress
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeAddressTest {
    @Test
    fun localNetworkAddressesAreHome() {
        listOf(
            "http://192.168.1.20:8096",
            "http://10.0.0.5:8096/emby",
            "http://172.20.1.1",
            "http://nas.local:8096",
            "http://localhost:8096",
            "http://[fd12:3456::1]:8096",
            "https://192-168-1-5.abc123.plex.direct:32400",
        ).forEach { assertTrue(isHomeAddress(it), it) }
    }

    @Test
    fun outsideAddressesAreNotHome() {
        listOf(
            "https://media.example.com",
            "http://86.12.4.9:8096",
            "http://100.64.0.5:8096",
            "http://172.32.0.1",
            "https://81-2-3-4.abc123.plex.direct:32400",
            "https://user@media.example.com:443/emby",
        ).forEach { assertFalse(isHomeAddress(it), it) }
    }
}
