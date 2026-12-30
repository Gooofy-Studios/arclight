package studio.gooofy.arclight.features.trakt.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.player.TitleRatings
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.features.trakt.domain.RatedTitle
import kotlin.time.Instant

@Serializable
data class SavedRatings(val imdb: Double?, val critics: Int?, val audience: Int?, val at: Instant) {
    fun toTitleRatings() = TitleRatings(imdb, critics, audience)
}

class TraktRatingsStore(private val preferences: PreferenceStore) {
    private val saved by lazy { read().toMutableMap() }

    operator fun get(title: RatedTitle): SavedRatings? = saved[title.path]

    fun save(title: RatedTitle, ratings: TitleRatings, at: Instant) {
        saved.remove(title.path)
        saved[title.path] = SavedRatings(ratings.imdb, ratings.critics, ratings.audience, at)
        while (saved.size > MAX_TITLES) saved.remove(saved.keys.first())
        preferences.putString(RATINGS_KEY, json.encodeToString(saved.toMap()))
    }

    private fun read(): Map<String, SavedRatings> = try {
        preferences.getString(RATINGS_KEY)?.let { json.decodeFromString(it) } ?: emptyMap()
    } catch (_: SerializationException) {
        emptyMap()
    }

    companion object {
        const val MAX_TITLES = 500
        private const val RATINGS_KEY = "trakt_ratings"
        private val json = Json { ignoreUnknownKeys = true }
    }
}
