package studio.gooofy.arclight.features.playback.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.domain.AudioLanguageSetting
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.WatchedThreshold

class DefaultPlaybackPreferences(private val store: PreferenceStore, client: ClientInfo) : PlaybackPreferences {
    private val _audioLanguage = MutableStateFlow(
        AudioLanguageSetting(chosen = AudioLanguage.find(store.getString(AUDIO_LANGUAGE_KEY)), device = AudioLanguage.find(client.languageCode)),
    )

    private val _watchedThreshold = MutableStateFlow(
        WatchedThreshold.options.firstOrNull { it.percent.toString() == store.getString(WATCHED_PERCENT_KEY) } ?: WatchedThreshold.Default,
    )

    override val audioLanguage: StateFlow<AudioLanguageSetting> = _audioLanguage.asStateFlow()
    override val watchedThreshold: StateFlow<WatchedThreshold> = _watchedThreshold.asStateFlow()

    override fun setAudioLanguage(language: AudioLanguage?) {
        store.putString(AUDIO_LANGUAGE_KEY, language?.code.orEmpty())
        _audioLanguage.update { it.copy(chosen = language) }
    }

    override fun setWatchedThreshold(threshold: WatchedThreshold) {
        store.putString(WATCHED_PERCENT_KEY, threshold.percent.toString())
        _watchedThreshold.value = threshold
    }

    private companion object {
        const val AUDIO_LANGUAGE_KEY = "playback_audio_language"
        const val WATCHED_PERCENT_KEY = "playback_watched_percent"
    }
}
