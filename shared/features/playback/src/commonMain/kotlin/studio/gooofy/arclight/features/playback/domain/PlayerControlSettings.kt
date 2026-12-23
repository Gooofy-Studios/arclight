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
    val standbySeconds: Int = DEFAULT_STANDBY_SECONDS,
    val screenOffMinutes: Int = DEFAULT_SCREEN_OFF_MINUTES,
) {
    companion object {
        const val DEFAULT_SKIP_SECONDS = 10
        const val DEFAULT_STANDBY_SECONDS = 30
        const val DEFAULT_SCREEN_OFF_MINUTES = 5
        const val NEVER = 0
        val SKIP_OPTIONS = listOf(5, DEFAULT_SKIP_SECONDS, 15, 30)
        val STANDBY_OPTIONS = listOf(NEVER, 15, DEFAULT_STANDBY_SECONDS, 60, 120, 300)
        val SCREEN_OFF_OPTIONS = listOf(NEVER, 1, 2, DEFAULT_SCREEN_OFF_MINUTES, 10, 30)
    }
}

enum class HoldSpeed(val rate: Double?, val label: String) {
    Off(null, "Off"),
    OneAndAHalf(1.5, "1.5x"),
    Twice(2.0, "2x"),
    Triple(3.0, "3x"),
}
