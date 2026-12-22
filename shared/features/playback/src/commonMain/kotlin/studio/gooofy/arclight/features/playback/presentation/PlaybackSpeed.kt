package studio.gooofy.arclight.features.playback.presentation

object PlaybackSpeed {
    const val NORMAL = 1.0
    val options: List<Double> = listOf(0.5, 0.75, NORMAL, 1.25, 1.5, 1.75, 2.0)

    fun stepped(speed: Double, isFaster: Boolean): Double =
        (if (isFaster) options.firstOrNull { it > speed } else options.lastOrNull { it < speed }) ?: speed

    fun label(speed: Double): String = if (speed == NORMAL) "Normal" else shortLabel(speed)

    fun shortLabel(speed: Double): String = "${speed.toString().removeSuffix(".0")}x"
}
