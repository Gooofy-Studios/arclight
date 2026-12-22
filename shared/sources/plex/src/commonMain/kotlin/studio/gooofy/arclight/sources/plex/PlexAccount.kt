package studio.gooofy.arclight.sources.plex

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.parameter
import io.ktor.http.HttpMethod
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.AccountLinking
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.LinkCode
import studio.gooofy.arclight.core.model.LinkedServer
import studio.gooofy.arclight.core.network.safeCall

class PlexAccount(http: HttpClient, client: ClientInfo) : AccountLinking {
    private val plex = PlexClient(http, client)

    override val linkUrl = "https://plex.tv/link"

    override suspend fun requestCode(deviceId: String): LinkCode = safeCall {
        send(HttpMethod.Post, "https://plex.tv/api/v2/pins", deviceId, token = null).body<PinDto>().let { LinkCode(it.id, it.code) }
    }

    override suspend fun token(code: LinkCode, deviceId: String): String? = safeCall {
        send(HttpMethod.Get, "https://plex.tv/api/v2/pins/${code.id}", deviceId, token = null).body<PinDto>().authToken
    }

    override suspend fun servers(accountToken: String, deviceId: String): List<LinkedServer> =
        resources(accountToken, deviceId).map { LinkedServer(it.clientIdentifier, it.name, owner = it.sourceTitle.takeIf { _ -> !it.owned }) }

    internal suspend fun user(accountToken: String, deviceId: String): AccountDto = safeCall {
        send(HttpMethod.Get, "$API/user", deviceId, accountToken).body()
    }

    internal suspend fun homeUsers(accountToken: String, deviceId: String): List<HomeUserDto> = safeCall {
        send(HttpMethod.Get, "$API/home/users", deviceId, accountToken).body<HomeDto>().users
    }

    internal suspend fun switchUser(accountToken: String, deviceId: String, user: HomeUserDto, pin: String): String = try {
        safeCall {
            send(HttpMethod.Post, "$API/home/users/${user.uuid}/switch", deviceId, accountToken) {
                if (pin.isNotEmpty()) parameter("pin", pin)
            }.body<AccountDto>().authToken ?: throw AppException(AppError.Unauthorized)
        }
    } catch (e: AppException) {
        throw if (e.error == AppError.Unauthorized && user.protected) AppException(AppError.WrongPin, e) else e
    }

    internal suspend fun server(accountToken: String, deviceId: String, serverId: String?): ResourceDto =
        resources(accountToken, deviceId).firstOrNull { it.clientIdentifier == serverId } ?: throw AppException(AppError.NoServerAccess)

    private suspend fun resources(accountToken: String, deviceId: String): List<ResourceDto> = safeCall {
        send(HttpMethod.Get, "$API/resources", deviceId, accountToken) {
            parameter("includeHttps", 1)
            parameter("includeRelay", 1)
        }.body<List<ResourceDto>>().filter { "server" in it.provides.split(',') }
    }

    private suspend fun send(method: HttpMethod, url: String, deviceId: String, token: String?, configure: HttpRequestBuilder.() -> Unit = {}) =
        plex.request(method, url, deviceId, token, configure)

    private companion object {
        const val API = "https://clients.plex.tv/api/v2"
    }
}

internal val ResourceDto.localAddresses: List<String>
    get() = usable { it.local }.flatMap { listOfNotNull(it.uri, "http://${it.address}:${it.port}".takeIf { _ -> !httpsRequired }) }.distinct()

internal val ResourceDto.remoteAddresses: List<String> get() = usable { !it.local && !it.relay }.map { it.uri }

internal val ResourceDto.relayAddresses: List<String> get() = usable { it.relay }.map { it.uri }

private fun ResourceDto.usable(matches: (ConnectionDto) -> Boolean) = connections.filter { !it.isIpv6 && matches(it) }
