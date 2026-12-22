package studio.gooofy.arclight.sources.plex

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.parameter
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.LibraryId
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Resolution
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.core.model.SoundFeature
import studio.gooofy.arclight.core.model.VideoRange
import studio.gooofy.arclight.core.model.WatchState

internal const val COLLECTIONS_LIBRARY = "collections"
internal const val PLAYLISTS_LIBRARY = "playlists"

internal data class Section(val key: String, val holdsShows: Boolean) {
    val libraryId = LibraryId("$PREFIX${if (holdsShows) SHOW else MOVIE}/$key")

    companion object {
        const val MOVIE = "movie"
        const val SHOW = "show"
        private const val PREFIX = "section/"

        fun of(id: ItemId?): Section? {
            val (type, key) = id?.value?.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)?.split('/') ?: return null
            return Section(key, holdsShows = type == SHOW)
        }
    }
}

internal fun HttpRequestBuilder.page(start: Int, size: Int) {
    parameter("X-Plex-Container-Start", start)
    parameter("X-Plex-Container-Size", size)
}

internal fun HttpRequestBuilder.types(types: Set<MediaItemType>) {
    parameter("type", types.mapNotNull { it.plexType }.takeIf { it.isNotEmpty() }?.joinToString(","))
}

internal fun HttpRequestBuilder.sort(sort: ItemSort) {
    parameter("sort", "${sort.field.plexSort}:${if (sort.descending) "desc" else "asc"}")
}

internal fun HttpRequestBuilder.filters(filters: ItemFilters, types: Set<MediaItemType>, surroundLayouts: List<String>) {
    parameter("genre", filters.genres.takeIf { it.isNotEmpty() }?.joinToString(","))
    parameter("resolution", filters.resolutions.takeIf { it.isNotEmpty() }?.joinToString(",") { it.plexResolution })
    filters.ranges.takeIf { it.isNotEmpty() }?.let { parameter(it.singleOrNull()?.plexFlag ?: "hdr", 1) }
    if (SoundFeature.TrueHD in filters.sounds) parameter("audioCodec", "truehd")
    if (SoundFeature.Surround in filters.sounds) parameter("audioLayout", surroundLayouts.joinToString(","))
    filters.watchState?.let { watchState(it, isShows = types == setOf(MediaItemType.Series)) }
}

internal fun HttpRequestBuilder.watchState(state: WatchState, isShows: Boolean) = when {
    state == WatchState.InProgress && isShows -> {
        parameter("viewedLeafCount>", 1)
        parameter("unwatchedLeaves", 1)
    }
    state == WatchState.InProgress -> parameter("inProgress", 1)
    else -> parameter(if (isShows) "unwatchedLeaves" else "unwatched", if (state == WatchState.Unwatched) 1 else 0)
}

internal val MediaItemType.plexType: Int?
    get() = when (this) {
        MediaItemType.Movie, MediaItemType.Video -> 1
        MediaItemType.Series -> 2
        MediaItemType.Season -> 3
        MediaItemType.Episode -> 4
        MediaItemType.Collection -> 18
        MediaItemType.Folder, MediaItemType.Playlist -> null
    }

private val SortField.plexSort: String
    get() = when (this) {
        SortField.Name -> "titleSort"
        SortField.DateAdded -> "addedAt"
        SortField.ReleaseDate -> "originallyAvailableAt"
        SortField.Rating -> "audienceRating"
        SortField.Runtime -> "duration"
    }

private val Resolution.plexResolution: String
    get() = when (this) {
        Resolution.UHD -> "4k"
        Resolution.FullHD -> "1080"
    }

private val VideoRange.plexFlag: String
    get() = when (this) {
        VideoRange.DolbyVision -> "dovi"
        VideoRange.HDR10 -> "hdr"
        VideoRange.HDR10Plus -> "hdr10plus"
    }
