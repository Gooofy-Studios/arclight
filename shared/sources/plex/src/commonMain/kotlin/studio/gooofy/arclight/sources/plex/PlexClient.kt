package studio.gooofy.arclight.sources.plex

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.SourceSession

internal const val TOKEN_PARAMETER = "X-Plex-Token"
internal const val SESSION_PARAMETER = "X-Plex-Session-Identifier"

internal class PlexClient(private val http: HttpClient, private val client: ClientInfo) {
    suspend fun container(session: SourceSession, path: String, configure: HttpRequestBuilder.() -> Unit = {}): ContainerDto =
        send(session, HttpMethod.Get, path, configure).body<ContainerResponseDto>().container

    suspend fun send(session: SourceSession, method: HttpMethod, path: String, configure: HttpRequestBuilder.() -> Unit = {}): HttpResponse =
        request(method, session.baseUrl + path, session.deviceId, session.accessToken, configure)

    suspend fun request(method: HttpMethod, url: String, deviceId: String, token: String?, configure: HttpRequestBuilder.() -> Unit = {}): HttpResponse =
        http.request(url) {
            this.method = method
            header(HttpHeaders.Accept, ContentType.Application.Json)
            identity(deviceId).forEach { (name, value) -> header(name, value) }
            token?.let { header(TOKEN_PARAMETER, it) }
            configure()
        }

    fun identity(deviceId: String): Map<String, String> = mapOf(
        "X-Plex-Client-Identifier" to deviceId,
        "X-Plex-Product" to client.appName,
        "X-Plex-Version" to client.appVersion,
        "X-Plex-Device-Name" to client.deviceName,
    )
}
