package studio.gooofy.arclight.features.trakt.domain

import kotlinx.serialization.Serializable
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.episodeKeys
import studio.gooofy.arclight.core.model.providerKeys
import studio.gooofy.arclight.core.model.showKeys
import studio.gooofy.arclight.core.player.ListedTitle
import studio.gooofy.arclight.core.player.TitleList
import studio.gooofy.arclight.core.player.TitleRatings
import kotlin.time.Duration
import kotlin.time.Instant

@Serializable
data class TraktConnection(
    val id: String,
    val username: String,
    val tokens: TraktTokens,
    val connectedAt: Instant,
)

@Serializable
data class TraktTokens(val access: String, val refresh: String, val expiresAt: Instant)

data class TraktActivities(val watched: String, val lists: String)

data class RemoteWatch(
    val type: MediaItemType,
    val traktId: Long,
    val providerIds: Map<String, String>,
    val at: Instant,
    val season: Int? = null,
    val episode: Int? = null,
) {
    val id: String get() = if (type == MediaItemType.Movie) "m$traktId" else "e$traktId.$season.$episode"
    val titleKeys: Set<String> get() = providerKeys(type, providerIds)
    val keys: Set<String> get() = if (type == MediaItemType.Movie) titleKeys else episodeKeys(providerIds, season, episode)
}

data class LocalWatch(
    val type: MediaItemType,
    val providerIds: Map<String, String>,
    val at: Instant?,
    val season: Int? = null,
    val episode: Int? = null,
) {
    val keys: Set<String> get() = if (type == MediaItemType.Movie) providerKeys(type, providerIds) else episodeKeys(providerIds, season, episode)
    val showKeys: Set<String> get() = if (type == MediaItemType.Movie) emptySet() else showKeys(providerIds)
}

data class HistoryPlay(val id: Long, val at: Instant, val season: Int? = null, val episode: Int? = null)

sealed interface RatedTitle {
    val path: String

    data class Movie(val imdbId: String) : RatedTitle {
        override val path: String get() = "movies/$imdbId"
    }

    data class Show(val imdbId: String) : RatedTitle {
        override val path: String get() = "shows/$imdbId"
    }

    data class Episode(val showImdbId: String, val season: Int, val number: Int) : RatedTitle {
        override val path: String get() = "shows/$showImdbId/seasons/$season/episodes/$number"
    }
}

data class TraktDeviceCode(val code: String, val userCode: String, val url: String, val interval: Duration, val lifetime: Duration)

interface TraktApi {
    suspend fun deviceCode(): TraktDeviceCode
    suspend fun deviceTokens(code: String): TraktTokens?
    suspend fun exchange(code: String, verifier: String): TraktTokens
    suspend fun refresh(refreshToken: String): TraktTokens
    suspend fun revoke(accessToken: String)
    suspend fun username(accessToken: String): String
    suspend fun activities(accessToken: String): TraktActivities
    suspend fun watched(accessToken: String): List<RemoteWatch>
    suspend fun plays(accessToken: String, title: RemoteWatch, from: Instant, to: Instant): List<HistoryPlay>
    suspend fun addPlays(accessToken: String, plays: List<LocalWatch>)
    suspend fun removePlays(accessToken: String, ids: List<Long>)
    suspend fun lists(accessToken: String): List<TitleList>
    suspend fun titles(accessToken: String, listId: String): List<ListedTitle>
    suspend fun ratings(title: RatedTitle): TitleRatings
}

sealed interface TraktError {
    data object Offline : TraktError
    data class Busy(val retryAfter: Duration?) : TraktError
    data object SignedOut : TraktError
    data object InvalidGrant : TraktError
    data object LimitReached : TraktError
    data object Rejected : TraktError
    data object Unknown : TraktError
}

class TraktException(val error: TraktError, cause: Throwable? = null) : Exception(error.toString(), cause)

const val WATCHLIST_ID = "watchlist"
