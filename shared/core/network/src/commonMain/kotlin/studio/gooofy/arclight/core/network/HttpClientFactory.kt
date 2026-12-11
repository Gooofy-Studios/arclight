package studio.gooofy.arclight.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

val networkJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

fun createHttpClient(engine: HttpClientEngineFactory<*> = platformHttpEngine()): HttpClient = HttpClient(engine) {
    expectSuccess = true
    install(ContentNegotiation) { json(networkJson) }
    install(HttpTimeout) {
        connectTimeoutMillis = 10_000
        requestTimeoutMillis = 30_000
    }
    install(Logging) { level = LogLevel.INFO }
}

internal expect fun platformHttpEngine(): HttpClientEngineFactory<*>
