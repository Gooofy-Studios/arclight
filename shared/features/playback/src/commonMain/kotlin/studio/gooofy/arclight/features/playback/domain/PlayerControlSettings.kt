package studio.gooofy.arclight.features.playback.domain

data class PlayerControlSettings(
    val showsEpisodeButtons: Boolean = true,
    val showsSkipButtons: Boolean = true,
    val skipSeconds: Int = DEFAULT_SKIP_SECONDS,
    val doubleTapSkips: Boolean = true,
    val swipeAdjusts: Boolean = true,
    val swipeSeeks: Boolean = true,
    val holdSpeed: HoldSpeed = HoldSpeed.Twice,
    val showsDownloadSpeed: Boolean = true,
    val boostsVolume: Boolean = false,
    val showsPauseScreen: Boolean = true,
) {
    companion object {
        const val DEFAULT_SKIP_SECONDS = 10
        const val PAUSE_SCREEN_SECONDS = 30
        val SKIP_OPTIONS = listOf(5, DEFAULT_SKIP_SECONDS, 15, 30)
    }
}

enum class HoldSpeed(val rate: Double?, val label: String) {
    Off(null, "Off"),
    OneAndAHalf(1.5, "1.5x"),
    Twice(2.0, "2x"),
    Triple(3.0, "3x"),
}
