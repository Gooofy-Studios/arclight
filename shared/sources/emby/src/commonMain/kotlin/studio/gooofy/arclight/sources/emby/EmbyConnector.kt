package studio.gooofy.arclight.sources.emby

import io.ktor.client.HttpClient
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.sources.embycommon.EmbyCompatibleConnector

class EmbyConnector(http: HttpClient, client: ClientInfo) : EmbyCompatibleConnector(http, client) {
    override val kind = SourceKind.Emby
    override val authorizationHeader = "X-Emby-Authorization"
    override val tokenHeader = "X-Emby-Token"
}
