package studio.gooofy.arclight.features.trakt.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.IOException
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.player.ListedTitle
import studio.gooofy.arclight.core.player.TitleList
import studio.gooofy.arclight.core.player.TitleRatings
import studio.gooofy.arclight.features.trakt.domain.HistoryPlay
import studio.gooofy.arclight.features.trakt.domain.LocalWatch
import studio.gooofy.arclight.features.trakt.domain.RatedTitle
import studio.gooofy.arclight.features.trakt.domain.RemoteWatch
import studio.gooofy.arclight.features.trakt.domain.TraktActivities
import studio.gooofy.arclight.features.trakt.domain.TraktApi
import studio.gooofy.arclight.features.trakt.domain.TraktDeviceCode
import studio.gooofy.arclight.features.trakt.domain.TraktError
import studio.gooofy.arclight.features.trakt.domain.TraktException
import studio.gooofy.arclight.features.trakt.domain.TraktTokens
import studio.gooofy.arclight.features.trakt.domain.WATCHLIST_ID
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class KtorTraktApi(
    private val http: HttpClient,
    private val app: TraktApp,
    private val now: () -> Instant = Clock.System::now,
) : TraktApi {
    private val writes = Mutex()

    override suspend fun deviceCode(): TraktDeviceCode {
        val response = auth("device/code", DeviceCodeRequest(app.clientId))
        val device = traktCall { response.body<DeviceCodeDto>() }
        return TraktDeviceCode(device.deviceCode, device.userCode, device.verificationUrl, device.interval.seconds, device.expiresIn.seconds)
    }

    override suspend fun deviceTokens(code: String): TraktTokens? = try {
        tokens("device/token", DeviceTokenRequest(app.clientId, code))
    } catch (e: TraktException) {
        if (!e.isStillWaiting) throw e
        null
    }

    override suspend fun exchange(code: String, verifier: String): TraktTokens =
        tokens("token", TokenRequest(app.clientId, app.redirectUri, "authorization_code", code = code, codeVerifier = verifier))

    override suspend fun refresh(refreshToken: String): TraktTokens =
        tokens("token", TokenRequest(app.clientId, app.redirectUri, "refresh_token", refreshToken = refreshToken))

    override suspend fun revoke(accessToken: String) {
        auth("revoke", RevokeRequest(accessToken, app.clientId))
    }

    override suspend fun username(accessToken: String): String = read<SettingsDto>(accessToken, "users/settings").user.username

    override suspend fun activities(accessToken: String): TraktActivities {
        val activities = read<ActivitiesDto>(accessToken, "sync/last_activities")
        return TraktActivities(
            watched = "${activities.movies.watchedAt}/${activities.episodes.watchedAt}",
            lists = "${activities.watchlist.updatedAt}/${activities.lists.updatedAt}",
        )
    }

    override suspend fun watched(accessToken: String): List<RemoteWatch> {
        val movies = pages<WatchedMovieDto>(accessToken, "sync/watched/movies").mapNotNull { it.toWatch() }
        val episodes = pages<WatchedShowDto>(accessToken, "sync/watched/shows") { parameter("extended", "progress") }.flatMap { it.toWatches() }
        return movies + episodes
    }

    override suspend fun plays(accessToken: String, title: RemoteWatch, from: Instant, to: Instant): List<HistoryPlay> {
        val type = if (title.type == MediaItemType.Movie) "movies" else "shows"
        return pages<HistoryDto>(accessToken, "sync/history/$type/${title.traktId}") {
            parameter("start_at", from.toString())
            parameter("end_at", to.toString())
        }.mapNotNull { play -> play.watchedAt?.let { HistoryPlay(play.id, it, play.episode?.season, play.episode?.number) } }
    }

    override suspend fun addPlays(accessToken: String, plays: List<LocalWatch>) = write(accessToken, "sync/history", AddHistoryRequest.of(plays))

    override suspend fun removePlays(accessToken: String, ids: List<Long>) = write(accessToken, "sync/history/remove", RemoveHistoryRequest(ids))

    override suspend fun lists(accessToken: String): List<TitleList> =
        pages<ListDto>(accessToken, "users/me/lists").mapNotNull { list -> list.ids.trakt?.let { TitleList(it.toString(), list.name) } }

    override suspend fun titles(accessToken: String, listId: String): List<ListedTitle> {
        val path = if (listId == WATCHLIST_ID) "users/me/watchlist/movie,show/added/desc" else "users/me/lists/$listId/items/movie,show"
        return pages<ListedDto>(accessToken, path).mapNotNull { it.toTitle() }
    }

    override suspend fun ratings(title: RatedTitle): TitleRatings {
        val response = get(accessToken = null, "${title.path}/ratings") { parameter("extended", "all") }
        return traktCall { response.body<RatingsDto>() }.toTitleRatings()
    }

    private suspend inline fun <reified T : Any> tokens(path: String, request: T): TraktTokens {
        val response = auth(path, request)
        val tokens = traktCall { response.body<TokenDto>() }
        return TraktTokens(tokens.accessToken, tokens.refreshToken, now() + tokens.expiresIn.seconds)
    }

    private suspend inline fun <reified T : Any> auth(path: String, body: T): HttpResponse = traktCall {
        http.post("$AUTH_URL/$path") {
            contentType(ContentType.Application.Json)
            userAgent()
            setBody(body)
        }
    }

    private suspend inline fun <reified T : Any> write(accessToken: String, path: String, body: T): Unit = writes.withLock {
        try {
            traktCall {
                http.post("$API_URL/$path") {
                    authorize(accessToken)
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
            }
        } finally {
            delay(WRITE_SPACING)
        }
    }

    private suspend inline fun <reified T> pages(
        accessToken: String,
        path: String,
        crossinline configure: HttpRequestBuilder.() -> Unit = {},
    ): List<T> {
        val items = mutableListOf<T>()
        for (page in 1..MAX_PAGES) {
            val response = get(accessToken, path) {
                parameter("page", page)
                parameter("limit", PAGE_SIZE)
                configure()
            }
            val found = traktCall { response.body<List<T>>() }
            items += found
            if (found.isEmpty() || response.headers[PAGE_HEADER] == null) break
        }
        return items
    }

    private suspend inline fun <reified T> read(accessToken: String, path: String): T {
        val response = get(accessToken, path)
        return traktCall { response.body<T>() }
    }

    private suspend inline fun get(accessToken: String?, path: String, crossinline configure: HttpRequestBuilder.() -> Unit = {}): HttpResponse =
        traktCall {
            http.get("$API_URL/$path") {
                authorize(accessToken)
                configure()
            }
        }

    private fun HttpRequestBuilder.authorize(accessToken: String?) {
        accessToken?.let(::bearerAuth)
        header("trakt-api-version", "2")
        header("trakt-api-key", app.clientId)
        userAgent()
    }

    private fun HttpRequestBuilder.userAgent() = header(HttpHeaders.UserAgent, app.userAgent)

    private companion object {
        const val AUTH_URL = "https://auth.trakt.tv/oauth"
        const val API_URL = "https://api.trakt.tv"
        const val PAGE_HEADER = "X-Pagination-Page"
        const val PAGE_SIZE = 250
        const val MAX_PAGES = 400
        val WRITE_SPACING = 1_100.milliseconds
    }
}

private suspend inline fun <T> traktCall(block: () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: ResponseException) {
    throw TraktException(e.response.traktError(), e)
} catch (e: Exception) {
    throw TraktException(if (e is IOException) TraktError.Offline else TraktError.Unknown, e)
}

private val TraktException.isStillWaiting: Boolean
    get() = (cause as? ResponseException)?.response?.status == HttpStatusCode.BadRequest

private suspend fun HttpResponse.traktError(): TraktError = when (status.value) {
    HttpStatusCode.BadRequest.value -> if ("invalid_grant" in bodyAsText()) TraktError.InvalidGrant else TraktError.Rejected
    HttpStatusCode.Unauthorized.value -> TraktError.SignedOut
    HttpStatusCode.TooManyRequests.value -> TraktError.Busy(headers[HttpHeaders.RetryAfter]?.toLongOrNull()?.seconds)
    ACCOUNT_LIMIT, ACCOUNT_LOCKED, VIP_ONLY -> TraktError.LimitReached
    in SERVER_ERRORS -> TraktError.Busy(retryAfter = null)
    else -> TraktError.Rejected
}

private const val ACCOUNT_LIMIT = 420
private const val ACCOUNT_LOCKED = 423
private const val VIP_ONLY = 426
private val SERVER_ERRORS = 500..599
