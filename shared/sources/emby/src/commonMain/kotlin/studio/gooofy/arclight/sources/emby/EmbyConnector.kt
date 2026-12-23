package studio.gooofy.arclight.sources.emby

import io.ktor.client.HttpClient
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.sources.embycommon.EmbyCompatibleConnector
import studio.gooofy.arclight.sources.embycommon.ServerRoutes
import kotlin.time.Instant

class EmbyConnector(http: HttpClient, client: ClientInfo) : EmbyCompatibleConnector(http, client) {
    override val kind = SourceKind.Emby
    override val authorizationHeader = "X-Emby-Authorization"
    override val tokenParameter = "api_key"
    override val routes: ServerRoutes = EmbyRoutes

    override fun recognizes(productName: String?): Boolean = productName == null || !productName.contains(SourceKind.Jellyfin.label, ignoreCase = true)

    override fun streamHeaders(session: SourceSession): Map<String, String> = mapOf("X-Emby-Token" to session.accessToken)

    override suspend fun suggestions(session: SourceSession, limit: Int): List<MediaItem> = userSuggestions(session, limit)

    override fun playedDate(playedAt: Instant): String = playedAt.toString().filter(Char::isDigit).take(TIMESTAMP_DIGITS)
}

private object EmbyRoutes : ServerRoutes {
    override fun views(userId: String) = "Users/$userId/Views"
    override fun items(userId: String) = "Users/$userId/Items"
    override fun item(userId: String, itemId: String) = "Users/$userId/Items/$itemId"
    override fun localTrailers(userId: String, itemId: String) = "Users/$userId/Items/$itemId/LocalTrailers"
    override fun specialFeatures(userId: String, itemId: String) = "Users/$userId/Items/$itemId/SpecialFeatures"
    override fun resume(userId: String) = "Users/$userId/Items/Resume"
    override fun latest(userId: String) = "Users/$userId/Items/Latest"
    override fun played(userId: String, itemId: String) = "Users/$userId/PlayedItems/$itemId"
    override fun favorite(userId: String, itemId: String) = "Users/$userId/FavoriteItems/$itemId"
}

private const val TIMESTAMP_DIGITS = 14
