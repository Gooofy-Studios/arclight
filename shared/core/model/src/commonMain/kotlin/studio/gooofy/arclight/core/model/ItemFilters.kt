package studio.gooofy.arclight.core.model

import kotlinx.serialization.Serializable

enum class SortField(val startsDescending: Boolean) {
    Name(false),
    DateAdded(true),
    ReleaseDate(true),
    Rating(true),
    Runtime(false),
}

data class ItemSort(val field: SortField = SortField.Name, val descending: Boolean = field.startsDescending)

enum class Resolution(val minWidth: Int, val maxWidth: Int?) {
    UHD(3200, null),
    FullHD(1800, 3199),
}

enum class VideoRange { DolbyVision, HDR10, HDR10Plus }

enum class SoundFeature { TrueHD, Surround }

enum class WatchState { Unwatched, InProgress, Watched }

@Serializable
data class ItemFilters(
    val resolutions: Set<Resolution> = emptySet(),
    val ranges: Set<VideoRange> = emptySet(),
    val sounds: Set<SoundFeature> = emptySet(),
    val watchState: WatchState? = null,
    val isFavorite: Boolean = false,
    val genres: Set<String> = emptySet(),
) {
    val isEmpty: Boolean get() = this == ItemFilters()
    val count: Int get() = resolutions.size + ranges.size + sounds.size + listOfNotNull(watchState).size + (if (isFavorite) 1 else 0) + genres.size
}
