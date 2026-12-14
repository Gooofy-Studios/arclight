package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.MediaItem

data class WatchedThreshold(val percent: Int) {
    fun isReached(item: MediaItem, positionSeconds: Double): Boolean {
        val creditsReached = item.details.creditsStartSeconds?.let { positionSeconds >= it } ?: false
        val percentReached = item.runtimeSeconds?.takeIf { it > 0 }?.let { positionSeconds >= it * percent / PERCENT } ?: false
        return creditsReached || percentReached
    }

    companion object {
        val options: List<WatchedThreshold> = listOf(80, 85, 90, 95).map(::WatchedThreshold)
        val Default = WatchedThreshold(90)

        private const val PERCENT = 100.0
    }
}
