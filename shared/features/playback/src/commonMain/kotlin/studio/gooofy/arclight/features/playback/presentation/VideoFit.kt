package studio.gooofy.arclight.features.playback.presentation

enum class VideoFit(val label: String) {
    Fit("Fit"),
    Fill("Fill"),
    Stretch("Stretch"),
    ;

    val next: VideoFit get() = entries[(ordinal + 1) % entries.size]

    fun pinched(zoomsIn: Boolean): VideoFit = if (zoomsIn) Fill else Fit
}
