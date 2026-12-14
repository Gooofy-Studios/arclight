package studio.gooofy.arclight.features.playback.presentation

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.domain.AudioLanguageSetting
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences

val AudioLanguageSetting.label: String
    get() = effective?.name ?: deviceOptionLabel

val AudioLanguageSetting.deviceOptionLabel: String
    get() = device?.let { "Device language (${it.name})" } ?: "Device language"

sealed interface PlaybackSettingsAction {
    data class SelectAudioLanguage(val language: AudioLanguage?) : PlaybackSettingsAction
}

class PlaybackSettingsViewModel(private val preferences: PlaybackPreferences) : ViewModel() {
    val audioLanguage: StateFlow<AudioLanguageSetting> = preferences.audioLanguage
    val languages: List<AudioLanguage> = AudioLanguage.all

    fun onAction(action: PlaybackSettingsAction) {
        when (action) {
            is PlaybackSettingsAction.SelectAudioLanguage -> preferences.setAudioLanguage(action.language)
        }
    }
}
