package studio.gooofy.arclight.features.playback.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.domain.AudioLanguageSetting
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.SkipMode
import studio.gooofy.arclight.features.playback.domain.WatchedThreshold

val WatchedThreshold.label: String
    get() = "$percent%"

val SkipMode.label: String
    get() = name

val AudioLanguageSetting.label: String
    get() = effective?.name ?: deviceOptionLabel

val AudioLanguageSetting.deviceOptionLabel: String
    get() = device?.let { "Device language (${it.name})" } ?: "Device language"

data class EpisodeSettings(val introSkip: SkipMode, val creditsSkip: SkipMode, val playsNextEpisode: Boolean)

private fun PlaybackPreferences.episodeSettings() = EpisodeSettings(introSkip.value, creditsSkip.value, playsNextEpisode.value)

sealed interface PlaybackSettingsAction {
    data class SelectAudioLanguage(val language: AudioLanguage?) : PlaybackSettingsAction
    data class SelectWatchedThreshold(val threshold: WatchedThreshold) : PlaybackSettingsAction
    data class SelectIntroSkip(val mode: SkipMode) : PlaybackSettingsAction
    data class SelectCreditsSkip(val mode: SkipMode) : PlaybackSettingsAction
    data class SetPlaysNextEpisode(val enabled: Boolean) : PlaybackSettingsAction
}

class PlaybackSettingsViewModel(private val preferences: PlaybackPreferences) : ViewModel() {
    val audioLanguage: StateFlow<AudioLanguageSetting> = preferences.audioLanguage
    val languages: List<AudioLanguage> = AudioLanguage.all
    val watchedThreshold: StateFlow<WatchedThreshold> = preferences.watchedThreshold
    val watchedThresholds: List<WatchedThreshold> = WatchedThreshold.options
    val skipModes: List<SkipMode> = SkipMode.entries
    val episodes: StateFlow<EpisodeSettings> = combine(preferences.introSkip, preferences.creditsSkip, preferences.playsNextEpisode, ::EpisodeSettings)
        .stateIn(viewModelScope, SharingStarted.Eagerly, preferences.episodeSettings())

    fun onAction(action: PlaybackSettingsAction) {
        when (action) {
            is PlaybackSettingsAction.SelectAudioLanguage -> preferences.setAudioLanguage(action.language)
            is PlaybackSettingsAction.SelectWatchedThreshold -> preferences.setWatchedThreshold(action.threshold)
            is PlaybackSettingsAction.SelectIntroSkip -> preferences.setIntroSkip(action.mode)
            is PlaybackSettingsAction.SelectCreditsSkip -> preferences.setCreditsSkip(action.mode)
            is PlaybackSettingsAction.SetPlaysNextEpisode -> preferences.setPlaysNextEpisode(action.enabled)
        }
    }
}
