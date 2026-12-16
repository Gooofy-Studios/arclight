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

enum class Resolution(val minWidth: Int?, val maxWidth: Int?) {
    UHD(3200, null),
    FullHD(1800, 3199),
    HD(1200, 1799),
    SD(null, 1199),
}

enum class VideoRange { DolbyVision, HDR10Plus, HDR10, HLG }

enum class AudioFormat(val codecs: List<String>) {
    TrueHD(listOf("truehd")),
    DTS(listOf("dts")),
    DolbyDigitalPlus(listOf("eac3")),
    DolbyDigital(listOf("ac3")),
    AAC(listOf("aac")),
}

enum class WatchedFilter { Unwatched, Watched }

@Serializable
data class ItemFilters(
    val genre: String? = null,
    val decade: Int? = null,
    val resolution: Resolution? = null,
    val range: VideoRange? = null,
    val audio: AudioFormat? = null,
    val watched: WatchedFilter? = null,
) {
    val isEmpty: Boolean get() = this == ItemFilters()
    val years: List<Int>? get() = decade?.let { (it until it + YEARS_PER_DECADE).toList() }

    private companion object {
        const val YEARS_PER_DECADE = 10
    }
}
