package studio.gooofy.arclight.features.playback.domain

import kotlinx.coroutines.flow.StateFlow

data class AudioLanguageSetting(val chosen: AudioLanguage?, val device: AudioLanguage?) {
    val effective: AudioLanguage? get() = chosen ?: device
}

interface PlaybackPreferences {
    val audioLanguage: StateFlow<AudioLanguageSetting>

    fun setAudioLanguage(language: AudioLanguage?)
}
