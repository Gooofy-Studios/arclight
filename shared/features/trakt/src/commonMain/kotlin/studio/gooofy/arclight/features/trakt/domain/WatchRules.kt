package studio.gooofy.arclight.features.trakt.domain

import kotlinx.serialization.Serializable
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.episodeKeys
import studio.gooofy.arclight.core.model.providerKeys
import studio.gooofy.arclight.core.model.titleKeys
import kotlin.time.Instant

enum class WatchChange { Finished, MarkedWatched, MarkedUnwatched }

@Serializable
data class QueuedChange(
    val change: WatchChange,
    val at: Instant,
    val sourceId: String,
    val itemId: String,
    val type: MediaItemType,
    val providerIds: Map<String, String>?,
    val seriesId: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
) {
    val keys: Set<String>
        get() = when {
            providerIds == null -> emptySet()
            type == MediaItemType.Episode -> episodeKeys(providerIds, season, episode)
            else -> providerKeys(type, providerIds)
        }

    fun isAbout(other: QueuedChange): Boolean =
        (sourceId == other.sourceId && itemId == other.itemId) || keys.any(other.keys::contains)
}

fun List<QueuedChange>.adding(change: QueuedChange): List<QueuedChange> {
    val overridden: (QueuedChange) -> Boolean = when (change.change) {
        WatchChange.Finished -> { _ -> false }
        WatchChange.MarkedWatched -> { queued -> queued.change == WatchChange.MarkedUnwatched }
        WatchChange.MarkedUnwatched -> { queued -> queued.change != WatchChange.MarkedUnwatched }
    }
    return filterNot { overridden(it) && it.isAbout(change) } + change
}

fun newWatches(watched: List<RemoteWatch>, known: Map<String, Long>?, connectedAt: Instant): List<RemoteWatch> = watched.filter { watch ->
    if (known == null) watch.at > connectedAt
    else known[watch.id].let { it == null || watch.at.epochSeconds > it }
}

class LocalUnwatches(private val times: Map<String, Long>) {
    fun outdates(watch: RemoteWatch): Boolean =
        (watch.keys + watch.titleKeys).any { key -> times[key]?.let { it >= watch.at.epochSeconds } == true }
}

typealias SentPlays = Map<String, List<Long>>

fun SentPlays.adding(plays: List<LocalWatch>): SentPlays {
    val sent = toMutableMap()
    plays.forEach { play ->
        val key = play.keys.minOrNull()
        val at = play.at
        if (key != null && at != null) sent[key] = sent[key].orEmpty() + at.epochSeconds
    }
    return sent
}

fun SentPlays.about(change: QueuedChange): SentPlays {
    val keys = change.keys
    return filterKeys { key -> key in keys || (change.type == MediaItemType.Series && keys.any { key.startsWith("$it/") }) }
        .mapValues { (_, times) -> times.filter { it <= change.at.epochSeconds } }
        .filterValues { it.isNotEmpty() }
}

fun SentPlays.removing(removed: SentPlays): SentPlays =
    mapValues { (key, times) -> times - removed[key].orEmpty().toSet() }.filterValues { it.isNotEmpty() }

fun SentPlays.includes(watch: RemoteWatch): Boolean =
    watch.keys.any { key -> this[key].orEmpty().any { isSamePlay(it, watch.at.epochSeconds) } }

fun isSamePlay(first: Long, second: Long): Boolean = first / TRAKT_TIME_STEP == second / TRAKT_TIME_STEP

fun MediaItem.localWatch(seriesProviderIds: Map<String, String>): LocalWatch? {
    val watch = when (type) {
        MediaItemType.Movie -> LocalWatch(type, providerIds, userData.lastPlayedAt)
        MediaItemType.Episode -> LocalWatch(type, seriesProviderIds, userData.lastPlayedAt, seasonNumber, episodeNumber)
        else -> null
    }
    return watch?.takeIf { titleKeys(this, seriesProviderIds).isNotEmpty() }
}

private const val TRAKT_TIME_STEP = 60L
