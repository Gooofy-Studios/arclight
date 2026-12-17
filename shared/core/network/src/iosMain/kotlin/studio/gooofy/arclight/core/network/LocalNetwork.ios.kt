package studio.gooofy.arclight.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import kotlinx.cinterop.CPointerVar
import platform.CoreFoundation.CFStringRef
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSURLAuthenticationMethodServerTrust
import platform.Foundation.NSURLCredential
import platform.Foundation.NSURLSessionAuthChallengeCancelAuthenticationChallenge
import platform.Foundation.NSURLSessionAuthChallengePerformDefaultHandling
import platform.Foundation.NSURLSessionAuthChallengeUseCredential
import platform.Foundation.credentialForTrust
import platform.Foundation.serverTrust
import platform.Security.SecPolicyCreateSSL
import platform.Security.SecTrustEvaluateWithError
import platform.Security.SecTrustSetPolicies
import platform.darwin.freeifaddrs
import platform.darwin.getifaddrs
import platform.darwin.ifaddrs
import platform.darwin.inet_ntop
import platform.posix.AF_INET
import platform.posix.INET_ADDRSTRLEN
import platform.posix.sockaddr_in
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.ByteVar
import studio.gooofy.arclight.core.model.LocalSubnet

private const val WIFI_INTERFACE = "en0"

@OptIn(ExperimentalForeignApi::class)
actual fun currentLocalSubnet(): LocalSubnet? = memScoped {
    val list = alloc<CPointerVar<ifaddrs>>()
    if (getifaddrs(list.ptr) != 0) return null
    try {
        var current = list.value
        while (current != null) {
            val entry = current.pointed
            val address = entry.ifa_addr?.reinterpret<sockaddr_in>()?.pointed
            val mask = entry.ifa_netmask?.reinterpret<sockaddr_in>()?.pointed
            if (entry.ifa_name?.toKString() == WIFI_INTERFACE && address != null && mask != null && address.sin_family.toInt() == AF_INET) {
                val text = allocArray<ByteVar>(INET_ADDRSTRLEN)
                inet_ntop(AF_INET, address.sin_addr.ptr, text, INET_ADDRSTRLEN.toUInt())
                return LocalSubnet(text.toKString(), mask.sin_addr.s_addr.countOneBits())
            }
            current = entry.ifa_next
        }
        null
    } finally {
        freeifaddrs(list.value)
    }
}

@OptIn(ExperimentalForeignApi::class)
actual fun createLocalProbeClient(certificateHost: String, timeoutMillis: Long): HttpClient = HttpClient(Darwin) {
    localProbeDefaults(timeoutMillis)
    engine {
        handleChallenge { _, _, challenge, completionHandler ->
            val trust = challenge.protectionSpace.serverTrust
            if (challenge.protectionSpace.authenticationMethod != NSURLAuthenticationMethodServerTrust || trust == null) {
                completionHandler(NSURLSessionAuthChallengePerformDefaultHandling, null)
                return@handleChallenge
            }
            val host: CFStringRef? = CFBridgingRetain(certificateHost)?.reinterpret()
            SecTrustSetPolicies(trust, SecPolicyCreateSSL(true, host))
            if (SecTrustEvaluateWithError(trust, null)) {
                completionHandler(NSURLSessionAuthChallengeUseCredential, NSURLCredential.credentialForTrust(trust))
            } else {
                completionHandler(NSURLSessionAuthChallengeCancelAuthenticationChallenge, null)
            }
        }
    }
}
