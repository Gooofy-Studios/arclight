package studio.gooofy.arclight.features.trakt.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.player.ListedTitle
import studio.gooofy.arclight.core.player.TitleRatings
import studio.gooofy.arclight.features.trakt.domain.LocalWatch
import studio.gooofy.arclight.features.trakt.domain.RemoteWatch
import kotlin.time.Instant

internal typealias TraktDate = @Serializable(LenientDateSerializer::class) Instant?

@Serializable
internal data class TokenRequest(
    @SerialName("client_id") val clientId: String,
    @SerialName("redirect_uri") val redirectUri: String,
    @SerialName("grant_type") val grantType: String,
    val code: String? = null,
    @SerialName("code_verifier") val codeVerifier: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
)

@Serializable
internal data class DeviceCodeRequest(@SerialName("client_id") val clientId: String)

@Serializable
internal data class DeviceCodeDto(
    @SerialName("device_code") val deviceCode: String,
    @SerialName("user_code") val userCode: String,
    @SerialName("verification_url") val verificationUrl: String,
    val interval: Long,
    @SerialName("expires_in") val expiresIn: Long,
)

@Serializable
internal data class DeviceTokenRequest(@SerialName("client_id") val clientId: String, val code: String)

@Serializable
internal data class RevokeRequest(val token: String, @SerialName("client_id") val clientId: String)

@Serializable
internal data class TokenDto(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in") val expiresIn: Long,
)

@Serializable
internal data class SettingsDto(val user: UserDto)

@Serializable
internal data class UserDto(val username: String)

@Serializable
internal data class ActivitiesDto(
    val movies: WatchedActivityDto,
    val episodes: WatchedActivityDto,
    val watchlist: UpdatedActivityDto,
    val lists: UpdatedActivityDto,
)

@Serializable
internal data class WatchedActivityDto(@SerialName("watched_at") val watchedAt: String? = null)

@Serializable
internal data class UpdatedActivityDto(@SerialName("updated_at") val updatedAt: String? = null)

@Serializable
internal data class IdsDto(
    val trakt: Long? = null,
    val imdb: String? = null,
    val tmdb: Long? = null,
    val tvdb: Long? = null,
) {
    val providerIds: Map<String, String>
        get() = buildMap {
            imdb?.let { put("imdb", it) }
            tmdb?.let { put("tmdb", it.toString()) }
            tvdb?.let { put("tvdb", it.toString()) }
        }

    companion object {
        fun of(watch: LocalWatch) = with(watch.providerIds) {
            IdsDto(
                imdb = get("imdb"),
                tmdb = get("tmdb")?.toLongOrNull(),
                tvdb = get("tvdb")?.toLongOrNull()?.takeIf { watch.type != MediaItemType.Movie },
            )
        }
    }
}

@Serializable
internal data class TitleDto(val ids: IdsDto)

@Serializable
internal data class WatchedMovieDto(@SerialName("last_watched_at") val lastWatchedAt: TraktDate = null, val movie: TitleDto) {
    fun toWatch(): RemoteWatch? {
        val traktId = movie.ids.trakt ?: return null
        return RemoteWatch(MediaItemType.Movie, traktId, movie.ids.providerIds, lastWatchedAt ?: Instant.DISTANT_PAST)
    }
}

@Serializable
internal data class WatchedShowDto(val show: TitleDto, val seasons: List<WatchedSeasonDto> = emptyList()) {
    fun toWatches(): List<RemoteWatch> {
        val traktId = show.ids.trakt ?: return emptyList()
        val providerIds = show.ids.providerIds
        return seasons.flatMap { season ->
            season.episodes.map { RemoteWatch(MediaItemType.Series, traktId, providerIds, it.lastWatchedAt ?: Instant.DISTANT_PAST, season.number, it.number) }
        }
    }
}

@Serializable
internal data class WatchedSeasonDto(val number: Int, val episodes: List<WatchedEpisodeDto> = emptyList())

@Serializable
internal data class WatchedEpisodeDto(val number: Int, @SerialName("last_watched_at") val lastWatchedAt: TraktDate = null)

@Serializable
internal data class HistoryDto(val id: Long, @SerialName("watched_at") val watchedAt: TraktDate = null, val episode: HistoryEpisodeDto? = null)

@Serializable
internal data class HistoryEpisodeDto(val season: Int, val number: Int)

@Serializable
internal data class AddHistoryRequest(val movies: List<PlayedMovieDto>, val shows: List<PlayedShowDto>) {
    companion object {
        fun of(plays: List<LocalWatch>): AddHistoryRequest {
            val (movies, episodes) = plays.partition { it.type == MediaItemType.Movie }
            return AddHistoryRequest(movies.map { PlayedMovieDto(IdsDto.of(it), it.watchedAt) }, shows(episodes))
        }

        private fun shows(episodes: List<LocalWatch>): List<PlayedShowDto> = episodes.groupBy(IdsDto::of).map { (ids, watches) ->
            PlayedShowDto(ids, watches.groupBy { it.season ?: 0 }.map { (season, inSeason) ->
                PlayedSeasonDto(season, inSeason.map { PlayedEpisodeDto(it.episode ?: 0, it.watchedAt) })
            })
        }

        private val LocalWatch.watchedAt: String get() = at?.let { Instant.fromEpochSeconds(it.epochSeconds).toString() } ?: "unknown"
    }
}

@Serializable
internal data class PlayedMovieDto(val ids: IdsDto, @SerialName("watched_at") val watchedAt: String)

@Serializable
internal data class PlayedShowDto(val ids: IdsDto, val seasons: List<PlayedSeasonDto>)

@Serializable
internal data class PlayedSeasonDto(val number: Int, val episodes: List<PlayedEpisodeDto>)

@Serializable
internal data class PlayedEpisodeDto(val number: Int, @SerialName("watched_at") val watchedAt: String)

@Serializable
internal data class RemoveHistoryRequest(val ids: List<Long>)

@Serializable
internal data class ListDto(val name: String, val ids: IdsDto)

@Serializable
internal data class ListedDto(val movie: TitleDto? = null, val show: TitleDto? = null) {
    fun toTitle(): ListedTitle? = when {
        movie != null -> ListedTitle(MediaItemType.Movie, movie.ids.providerIds)
        show != null -> ListedTitle(MediaItemType.Series, show.ids.providerIds)
        else -> null
    }
}

@Serializable
internal data class RatingsDto(
    val imdb: ImdbRatingDto? = null,
    @SerialName("rotten_tomatoes") val rottenTomatoes: RottenTomatoesDto? = null,
) {
    fun toTitleRatings() = TitleRatings(imdb?.rating?.takeIf { it > 0 }, rottenTomatoes?.rating, rottenTomatoes?.userRating)
}

@Serializable
internal data class ImdbRatingDto(val rating: Double? = null)

@Serializable
internal data class RottenTomatoesDto(val rating: Int? = null, @SerialName("user_rating") val userRating: Int? = null)

internal object LenientDateSerializer : KSerializer<Instant?> {
    private val text = String.serializer().nullable

    override val descriptor: SerialDescriptor = text.descriptor

    override fun deserialize(decoder: Decoder): Instant? = decoder.decodeSerializableValue(text)?.let(Instant::parseOrNull)

    override fun serialize(encoder: Encoder, value: Instant?) = encoder.encodeSerializableValue(text, value?.toString())
}
