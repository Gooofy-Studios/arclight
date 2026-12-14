package studio.gooofy.arclight.features.playback.domain

import kotlinx.coroutines.flow.StateFlow

data class AudioLanguageSetting(val chosen: AudioLanguage?, val device: AudioLanguage?) {
    val effective: AudioLanguage? get() = chosen ?: device
}

interface PlaybackPreferences {
    val audioLanguage: StateFlow<AudioLanguageSetting>

    val watchedThreshold: StateFlow<WatchedThreshold>

    fun setAudioLanguage(language: AudioLanguage?)
    fun setWatchedThreshold(threshold: WatchedThreshold)
}
