package studio.gooofy.arclight.features.trakt.domain

import kotlinx.serialization.Serializable

@Serializable
data class TraktOptions(
    val sendsPlays: Boolean = true,
    val sendsMarked: Boolean = true,
    val receivesPlays: Boolean = true,
) {
    val canCompare: Boolean get() = sendsPlays || receivesPlays

    fun sends(change: WatchChange): Boolean = sendsPlays && (sendsMarked || change != WatchChange.MarkedWatched)
}
