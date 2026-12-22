package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings

enum class SwipeZone {
    Volume,
    Seek,
    Brightness;

    companion object {
        fun of(startFraction: Double, dx: Double, dy: Double, controls: PlayerControlSettings): SwipeZone? =
            at(startFraction, controls)?.takeIf { (it == Seek) == SwipeSeek.isSideways(dx, dy) }

        private fun at(startFraction: Double, controls: PlayerControlSettings): SwipeZone? {
            val zones = enabled(controls)
            return zones.getOrNull((startFraction * zones.size).toInt().coerceIn(0, maxOf(zones.lastIndex, 0)))
        }

        private fun enabled(controls: PlayerControlSettings): List<SwipeZone> =
            entries.filter { if (it == Seek) controls.swipeSeeks else controls.swipeAdjusts }
    }
}
