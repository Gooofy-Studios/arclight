package studio.gooofy.arclight.features.playback.domain

import kotlinx.coroutines.flow.StateFlow

data class AudioLanguageSetting(val chosen: AudioLanguage?, val device: AudioLanguage?) {
    val effective: AudioLanguage? get() = chosen ?: device
}

interface PlaybackPreferences {
    val audioLanguage: StateFlow<AudioLanguageSetting>

    val watchedThreshold: StateFlow<WatchedThreshold>

    val introSkip: StateFlow<SkipMode>

    val creditsSkip: StateFlow<SkipMode>

    val playsNextEpisode: StateFlow<Boolean>

    val subtitleStyle: StateFlow<SubtitleStyle>

    fun setAudioLanguage(language: AudioLanguage?)
    fun setWatchedThreshold(threshold: WatchedThreshold)
    fun setIntroSkip(mode: SkipMode)
    fun setCreditsSkip(mode: SkipMode)
    fun setPlaysNextEpisode(enabled: Boolean)
    fun setSubtitleStyle(style: SubtitleStyle)
}
