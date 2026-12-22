package studio.gooofy.arclight.sources.plex

import studio.gooofy.arclight.core.model.ContentRating
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceSession

internal val ContentRating.allowedRatings: List<String>
    get() = ContentRating.entries.filter { it <= this }.flatMap { it.equivalents }

private val ContentRating.equivalents: List<String>
    get() = when (this) {
        ContentRating.G -> listOf("G", "TV-G", "TV-Y")
        ContentRating.PG -> listOf("PG", "TV-PG", "TV-Y7", "TV-Y7-FV")
        ContentRating.PG13 -> listOf("PG-13", "TV-14")
        ContentRating.R -> listOf("R", "TV-MA")
    }

internal fun List<MediaItem>.withinRating(session: SourceSession): List<MediaItem> {
    val allowed = session.maxRating?.allowedRatings ?: return this
    return filter { it.type !in RATED_TYPES || it.details.officialRating in allowed }
}

private val RATED_TYPES = setOf(MediaItemType.Movie, MediaItemType.Series, MediaItemType.Episode, MediaItemType.Video)
