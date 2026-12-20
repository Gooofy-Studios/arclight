package studio.gooofy.arclight.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.net.Inet4Address
import java.net.NetworkInterface
import javax.net.ssl.HttpsURLConnection
import studio.gooofy.arclight.core.model.LocalSubnet

private val LOCAL_INTERFACE_PREFIXES = listOf("wlan", "eth")

actual fun currentLocalSubnet(): LocalSubnet? =
    NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
        .filter { it.isUp && !it.isLoopback && !it.isVirtual && it.isWifiOrEthernet }
        .flatMap { it.interfaceAddresses }
        .firstOrNull { (it.address as? Inet4Address)?.isSiteLocalAddress == true }
        ?.let { LocalSubnet(it.address.hostAddress.orEmpty(), it.networkPrefixLength.toInt()) }

private val NetworkInterface.isWifiOrEthernet: Boolean
    get() = LOCAL_INTERFACE_PREFIXES.any(name::startsWith)

actual fun createLocalProbeClient(certificateHost: String, timeoutMillis: Long): HttpClient = HttpClient(OkHttp) {
    localProbeDefaults(timeoutMillis)
    engine {
        config {
            hostnameVerifier { _, session -> HttpsURLConnection.getDefaultHostnameVerifier().verify(certificateHost, session) }
        }
    }
}
