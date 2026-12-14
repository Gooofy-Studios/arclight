package studio.gooofy.arclight.features.playback.presentation

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.domain.AudioLanguageSetting
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.WatchedThreshold

val WatchedThreshold.label: String
    get() = "$percent%"

val AudioLanguageSetting.label: String
    get() = effective?.name ?: deviceOptionLabel

val AudioLanguageSetting.deviceOptionLabel: String
    get() = device?.let { "Device language (${it.name})" } ?: "Device language"

sealed interface PlaybackSettingsAction {
    data class SelectAudioLanguage(val language: AudioLanguage?) : PlaybackSettingsAction
    data class SelectWatchedThreshold(val threshold: WatchedThreshold) : PlaybackSettingsAction
}

class PlaybackSettingsViewModel(private val preferences: PlaybackPreferences) : ViewModel() {
    val audioLanguage: StateFlow<AudioLanguageSetting> = preferences.audioLanguage
    val languages: List<AudioLanguage> = AudioLanguage.all
    val watchedThreshold: StateFlow<WatchedThreshold> = preferences.watchedThreshold
    val watchedThresholds: List<WatchedThreshold> = WatchedThreshold.options

    fun onAction(action: PlaybackSettingsAction) {
        when (action) {
            is PlaybackSettingsAction.SelectAudioLanguage -> preferences.setAudioLanguage(action.language)
            is PlaybackSettingsAction.SelectWatchedThreshold -> preferences.setWatchedThreshold(action.threshold)
        }
    }
}
