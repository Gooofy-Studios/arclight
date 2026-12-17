package studio.gooofy.arclight.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import studio.gooofy.arclight.core.model.LocalSubnet

expect fun currentLocalSubnet(): LocalSubnet?

expect fun createLocalProbeClient(certificateHost: String, timeoutMillis: Long): HttpClient

internal fun HttpClientConfig<*>.localProbeDefaults(timeoutMillis: Long) {
    expectSuccess = true
    install(ContentNegotiation) { json(networkJson) }
    install(HttpTimeout) {
        connectTimeoutMillis = timeoutMillis
        requestTimeoutMillis = timeoutMillis
    }
}
