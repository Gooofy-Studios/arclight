package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Resolution
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.core.model.SoundFeature
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.VideoRange
import studio.gooofy.arclight.core.model.WatchState
import studio.gooofy.arclight.features.library.domain.BrowseTarget

enum class FilterGroupKind { Picture, Sound, Activity, Genre }

data class FilterOption(val label: String, val isSelected: Boolean)

data class FilterGroup(val kind: FilterGroupKind, val title: String, val options: List<FilterOption>)

data class SortOption(val sort: ItemSort, val label: String, val isSelected: Boolean)

val SortField.label: String
    get() = when (this) {
        SortField.DateAdded -> "Recently added"
        SortField.Name -> "Title"
        SortField.ReleaseDate -> "Year"
        SortField.Rating -> "Rating"
        SortField.Runtime -> "Runtime"
    }

val ItemSort.directionLabel: String
    get() = when (field) {
        SortField.Name -> if (descending) "Z to A" else "A to Z"
        SortField.DateAdded, SortField.ReleaseDate -> if (descending) "Newest first" else "Oldest first"
        SortField.Rating -> if (descending) "Highest first" else "Lowest first"
        SortField.Runtime -> if (descending) "Longest first" else "Shortest first"
    }

internal fun sortOptions(current: ItemSort): List<SortOption> = SORT_ORDER.map { field ->
    val isSelected = field == current.field
    SortOption(if (isSelected) current else ItemSort(field), field.label, isSelected)
}

internal fun ItemSort.next(field: SortField): ItemSort = if (field == this.field) copy(descending = !descending) else ItemSort(field)

internal enum class MediaFilters { None, Resolution, All }

internal class FilterChoices(
    private val genres: List<String>,
    private val mediaFilters: MediaFilters,
    private val hasFavorites: Boolean = true,
) {
    constructor(genres: List<String>, target: BrowseTarget, sessions: List<SourceSession>) :
        this(genres, target.mediaFilters(sessions), target.hasFavorites(sessions))

    fun groups(filters: ItemFilters): List<FilterGroup> = kinds.map { kind ->
        FilterGroup(kind, kind.title, values(kind).map { FilterOption(filterLabel(it), filters.has(it)) })
    }

    fun toggle(filters: ItemFilters, kind: FilterGroupKind, index: Int): ItemFilters {
        val value = values(kind).getOrNull(index) ?: return filters
        return when (value) {
            is Resolution -> filters.copy(resolutions = filters.resolutions.toggled(value))
            is VideoRange -> filters.copy(ranges = filters.ranges.toggled(value))
            is SoundFeature -> filters.copy(sounds = filters.sounds.toggled(value))
            is WatchState -> filters.copy(watchState = value.takeIf { it != filters.watchState })
            Favorites -> filters.copy(isFavorite = !filters.isFavorite)
            else -> filters.copy(genres = filters.genres.toggled(value as String))
        }
    }

    private val kinds: List<FilterGroupKind>
        get() = FilterGroupKind.entries.filter { values(it).isNotEmpty() }

    private fun values(kind: FilterGroupKind): List<Any> = when (kind) {
        FilterGroupKind.Picture -> Resolution.entries.takeIf { mediaFilters != MediaFilters.None }.orEmpty() + VideoRange.entries.takeIf { mediaFilters == MediaFilters.All }.orEmpty()
        FilterGroupKind.Sound -> SoundFeature.entries.takeIf { mediaFilters == MediaFilters.All }.orEmpty()
        FilterGroupKind.Activity -> WatchState.entries + listOfNotNull(Favorites.takeIf { hasFavorites })
        FilterGroupKind.Genre -> genres
    }

    private fun ItemFilters.has(value: Any): Boolean = when (value) {
        is Resolution -> value in resolutions
        is VideoRange -> value in ranges
        is SoundFeature -> value in sounds
        is WatchState -> value == watchState
        Favorites -> isFavorite
        else -> value in genres
    }
}

val ItemFilters.labels: List<String>
    get() = (resolutions + ranges + sounds + listOfNotNull(watchState, Favorites.takeIf { isFavorite }) + genres).map(::filterLabel)

private data object Favorites

private fun <T> Set<T>.toggled(value: T): Set<T> = if (value in this) this - value else this + value

private fun filterLabel(value: Any): String = when (value) {
    Resolution.UHD -> "4K"
    Resolution.FullHD -> "1080p"
    VideoRange.DolbyVision -> "Dolby Vision"
    VideoRange.HDR10 -> "HDR10"
    VideoRange.HDR10Plus -> "HDR10+"
    SoundFeature.TrueHD -> "TrueHD"
    SoundFeature.Surround -> "5.1 or more"
    WatchState.Unwatched -> "Unwatched"
    WatchState.InProgress -> "In progress"
    WatchState.Watched -> "Watched"
    Favorites -> "Favorites"
    else -> value.toString()
}

private val SORT_ORDER = listOf(SortField.DateAdded, SortField.Name, SortField.ReleaseDate, SortField.Rating, SortField.Runtime)

internal fun BrowseTarget.mediaFilters(sessions: List<SourceSession>): MediaFilters {
    val sourceIds = sources.map { it.sourceId }
    return when {
        itemTypes.none { it != MediaItemType.Series } -> MediaFilters.None
        sessions.any { it.sourceId in sourceIds && !it.kind.filtersByFormat } -> MediaFilters.Resolution
        else -> MediaFilters.All
    }
}

private fun BrowseTarget.hasFavorites(sessions: List<SourceSession>): Boolean {
    val sourceIds = sources.map { it.sourceId }
    return sessions.none { it.sourceId in sourceIds } || sessions.any { it.sourceId in sourceIds && it.kind.hasFavorites }
}

private val FilterGroupKind.title: String
    get() = when (this) {
        FilterGroupKind.Picture -> "Picture"
        FilterGroupKind.Sound -> "Sound"
        FilterGroupKind.Activity -> "Your activity"
        FilterGroupKind.Genre -> "Genre"
    }
