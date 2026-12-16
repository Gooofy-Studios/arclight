package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.AudioFormat
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.Resolution
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.core.model.VideoRange
import studio.gooofy.arclight.core.model.WatchedFilter

enum class FilterKind { Genre, Decade, Resolution, Range, Audio, Watched }

data class FilterChip(val kind: FilterKind, val title: String, val options: List<String>, val selectedIndex: Int?) {
    val isActive: Boolean get() = selectedIndex != null
    val label: String get() = selectedIndex?.let(options::get) ?: title
}

val SortField.label: String
    get() = when (this) {
        SortField.Name -> "Name"
        SortField.DateAdded -> "Date added"
        SortField.ReleaseDate -> "Release date"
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

internal class FilterChoices(private val genres: List<String>, private val includesMediaFilters: Boolean) {
    fun chips(filters: ItemFilters): List<FilterChip> = kinds.map { kind ->
        val values = values(kind)
        FilterChip(kind, kind.title, values.map(::filterLabel), values.indexOf(filters[kind]).takeIf { it >= 0 })
    }

    fun select(filters: ItemFilters, kind: FilterKind, index: Int?): ItemFilters {
        val value = index?.let { values(kind).getOrNull(it) }
        return when (kind) {
            FilterKind.Genre -> filters.copy(genre = value as String?)
            FilterKind.Decade -> filters.copy(decade = value as Int?)
            FilterKind.Resolution -> filters.copy(resolution = value as Resolution?)
            FilterKind.Range -> filters.copy(range = value as VideoRange?)
            FilterKind.Audio -> filters.copy(audio = value as AudioFormat?)
            FilterKind.Watched -> filters.copy(watched = value as WatchedFilter?)
        }
    }

    private val kinds: List<FilterKind>
        get() = FilterKind.entries.filter { (it != FilterKind.Genre || genres.isNotEmpty()) && (includesMediaFilters || !it.isMediaFilter) }

    private fun values(kind: FilterKind): List<Any> = when (kind) {
        FilterKind.Genre -> genres
        FilterKind.Decade -> DECADES
        FilterKind.Resolution -> Resolution.entries
        FilterKind.Range -> VideoRange.entries
        FilterKind.Audio -> AudioFormat.entries
        FilterKind.Watched -> WatchedFilter.entries
    }

    private operator fun ItemFilters.get(kind: FilterKind): Any? = when (kind) {
        FilterKind.Genre -> genre
        FilterKind.Decade -> decade
        FilterKind.Resolution -> resolution
        FilterKind.Range -> range
        FilterKind.Audio -> audio
        FilterKind.Watched -> watched
    }

    private companion object {
        val DECADES = (2020 downTo 1930 step 10).toList()
    }
}

val ItemFilters.labels: List<String>
    get() = listOfNotNull(genre, range, resolution, audio, decade, watched).map(::filterLabel)

private fun filterLabel(value: Any): String = when (value) {
    is Int -> "${value}s"
    is Resolution -> value.label
    is VideoRange -> value.label
    is AudioFormat -> value.label
    is WatchedFilter -> value.label
    else -> value.toString()
}

private val FilterKind.isMediaFilter: Boolean
    get() = this in setOf(FilterKind.Resolution, FilterKind.Range, FilterKind.Audio)

private val FilterKind.title: String
    get() = when (this) {
        FilterKind.Genre -> "Genre"
        FilterKind.Decade -> "Decade"
        FilterKind.Resolution -> "Resolution"
        FilterKind.Range -> "HDR"
        FilterKind.Audio -> "Audio"
        FilterKind.Watched -> "Watched"
    }

private val Resolution.label: String
    get() = when (this) {
        Resolution.UHD -> "4K"
        Resolution.FullHD -> "1080p"
        Resolution.HD -> "720p"
        Resolution.SD -> "SD"
    }

private val VideoRange.label: String
    get() = when (this) {
        VideoRange.DolbyVision -> "Dolby Vision"
        VideoRange.HDR10Plus -> "HDR10+"
        VideoRange.HDR10 -> "HDR10"
        VideoRange.HLG -> "HLG"
    }

private val AudioFormat.label: String
    get() = when (this) {
        AudioFormat.TrueHD -> "TrueHD"
        AudioFormat.DTS -> "DTS"
        AudioFormat.DolbyDigitalPlus -> "Dolby Digital Plus"
        AudioFormat.DolbyDigital -> "Dolby Digital"
        AudioFormat.AAC -> "AAC"
    }

private val WatchedFilter.label: String
    get() = when (this) {
        WatchedFilter.Unwatched -> "Unwatched"
        WatchedFilter.Watched -> "Watched"
    }
