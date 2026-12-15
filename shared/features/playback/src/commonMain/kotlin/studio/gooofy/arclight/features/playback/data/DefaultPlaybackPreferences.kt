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
import studio.gooofy.arclight.features.playback.domain.SkipMode
import studio.gooofy.arclight.features.playback.domain.WatchedThreshold

class DefaultPlaybackPreferences(private val store: PreferenceStore, client: ClientInfo) : PlaybackPreferences {
    private val _audioLanguage = MutableStateFlow(
        AudioLanguageSetting(chosen = AudioLanguage.find(store.getString(AUDIO_LANGUAGE_KEY)), device = AudioLanguage.find(client.languageCode)),
    )

    private val _watchedThreshold = MutableStateFlow(
        WatchedThreshold.options.firstOrNull { it.percent.toString() == store.getString(WATCHED_PERCENT_KEY) } ?: WatchedThreshold.Default,
    )

    private val _introSkip = MutableStateFlow(skipMode(INTRO_SKIP_KEY))
    private val _creditsSkip = MutableStateFlow(skipMode(CREDITS_SKIP_KEY))
    private val _playsNextEpisode = MutableStateFlow(store.getString(PLAYS_NEXT_KEY) != false.toString())

    override val audioLanguage: StateFlow<AudioLanguageSetting> = _audioLanguage.asStateFlow()
    override val watchedThreshold: StateFlow<WatchedThreshold> = _watchedThreshold.asStateFlow()
    override val introSkip: StateFlow<SkipMode> = _introSkip.asStateFlow()
    override val creditsSkip: StateFlow<SkipMode> = _creditsSkip.asStateFlow()
    override val playsNextEpisode: StateFlow<Boolean> = _playsNextEpisode.asStateFlow()

    override fun setAudioLanguage(language: AudioLanguage?) {
        store.putString(AUDIO_LANGUAGE_KEY, language?.code.orEmpty())
        _audioLanguage.update { it.copy(chosen = language) }
    }

    override fun setWatchedThreshold(threshold: WatchedThreshold) {
        store.putString(WATCHED_PERCENT_KEY, threshold.percent.toString())
        _watchedThreshold.value = threshold
    }

    override fun setIntroSkip(mode: SkipMode) {
        store.putString(INTRO_SKIP_KEY, mode.name)
        _introSkip.value = mode
    }

    override fun setCreditsSkip(mode: SkipMode) {
        store.putString(CREDITS_SKIP_KEY, mode.name)
        _creditsSkip.value = mode
    }

    override fun setPlaysNextEpisode(enabled: Boolean) {
        store.putString(PLAYS_NEXT_KEY, enabled.toString())
        _playsNextEpisode.value = enabled
    }

    private fun skipMode(key: String): SkipMode = SkipMode.entries.firstOrNull { it.name == store.getString(key) } ?: SkipMode.Ask

    private companion object {
        const val AUDIO_LANGUAGE_KEY = "playback_audio_language"
        const val WATCHED_PERCENT_KEY = "playback_watched_percent"
        const val INTRO_SKIP_KEY = "playback_intro_skip"
        const val CREDITS_SKIP_KEY = "playback_credits_skip"
        const val PLAYS_NEXT_KEY = "playback_plays_next_episode"
    }
}
