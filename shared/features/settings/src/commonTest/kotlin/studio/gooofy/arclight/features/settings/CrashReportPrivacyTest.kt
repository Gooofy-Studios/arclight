package studio.gooofy.arclight.features.settings

import studio.gooofy.arclight.features.settings.domain.CrashReportPrivacy.withoutAddresses
import kotlin.test.Test
import kotlin.test.assertEquals

class CrashReportPrivacyTest {
    @Test
    fun removesUrls() = assertEquals(
        "Bad response from <address> (500)",
        withoutAddresses("Bad response from https://emby.example.com:8920/Items?api_key=abc (500)"),
    )

    @Test
    fun removesHostNames() {
        assertEquals("Unable to resolve host \"<address>\"", withoutAddresses("Unable to resolve host \"nas\""))
        assertEquals("Hostname <address> not verified", withoutAddresses("Hostname media.example.co.uk not verified"))
    }

    @Test
    fun removesIpAddresses() {
        assertEquals("Failed to connect to <address>", withoutAddresses("Failed to connect to nas/192.168.1.5:8096"))
        assertEquals("Failed to connect to <address>", withoutAddresses("Failed to connect to /[fd00:1:2:3:4:5:6:7]:8096"))
    }

    @Test
    fun keepsOrdinaryMessages() {
        val message = "java.lang.IllegalStateException: Expected 3 items at 12:30:05 in studio.gooofy.arclight.Home"
        assertEquals(message, withoutAddresses(message))
    }
}
