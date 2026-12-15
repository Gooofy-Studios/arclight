package studio.gooofy.arclight.features.playback.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.features.playback.domain.DolbyVisionChoice
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.domain.AudioLanguageSetting
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.SkipMode
import studio.gooofy.arclight.features.playback.domain.SubtitleBackground
import studio.gooofy.arclight.features.playback.domain.SubtitleColor
import studio.gooofy.arclight.features.playback.domain.SubtitlePosition
import studio.gooofy.arclight.features.playback.domain.SubtitleSize
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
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
    private val _subtitleStyle = MutableStateFlow(
        SubtitleStyle(
            size = stored(SUBTITLE_SIZE_KEY) ?: SubtitleSize.Medium,
            color = stored(SUBTITLE_COLOR_KEY) ?: SubtitleColor.White,
            background = stored(SUBTITLE_BACKGROUND_KEY) ?: SubtitleBackground.Box,
            position = stored(SUBTITLE_POSITION_KEY) ?: SubtitlePosition.Bottom,
        ),
    )

    override val audioLanguage: StateFlow<AudioLanguageSetting> = _audioLanguage.asStateFlow()
    override val watchedThreshold: StateFlow<WatchedThreshold> = _watchedThreshold.asStateFlow()
    override val introSkip: StateFlow<SkipMode> = _introSkip.asStateFlow()
    override val creditsSkip: StateFlow<SkipMode> = _creditsSkip.asStateFlow()
    override val playsNextEpisode: StateFlow<Boolean> = _playsNextEpisode.asStateFlow()
    override val subtitleStyle: StateFlow<SubtitleStyle> = _subtitleStyle.asStateFlow()

    private val _prefersHdr10 = MutableStateFlow(store.getString(PREFERS_HDR10_KEY) == true.toString())
    override val prefersHdr10: StateFlow<Boolean> = _prefersHdr10.asStateFlow()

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

    override fun setSubtitleStyle(style: SubtitleStyle) {
        store.putString(SUBTITLE_SIZE_KEY, style.size.name)
        store.putString(SUBTITLE_COLOR_KEY, style.color.name)
        store.putString(SUBTITLE_BACKGROUND_KEY, style.background.name)
        store.putString(SUBTITLE_POSITION_KEY, style.position.name)
        _subtitleStyle.value = style
    }

    override fun setPrefersHdr10(enabled: Boolean) {
        store.putString(PREFERS_HDR10_KEY, enabled.toString())
        _prefersHdr10.value = enabled
    }

    override fun dolbyVisionChoice(sourceId: SourceId, itemId: ItemId): DolbyVisionChoice =
        stored(dolbyVisionKey(sourceId, itemId)) ?: DolbyVisionChoice.Default

    override fun setDolbyVisionChoice(sourceId: SourceId, itemId: ItemId, choice: DolbyVisionChoice) {
        store.putString(dolbyVisionKey(sourceId, itemId), choice.name)
    }

    private fun dolbyVisionKey(sourceId: SourceId, itemId: ItemId) = "$DOLBY_VISION_KEY_PREFIX${sourceId.value}_${itemId.value}"

    private fun skipMode(key: String): SkipMode = stored(key) ?: SkipMode.Ask

    private inline fun <reified T : Enum<T>> stored(key: String): T? = enumValues<T>().firstOrNull { it.name == store.getString(key) }

    private companion object {
        const val AUDIO_LANGUAGE_KEY = "playback_audio_language"
        const val WATCHED_PERCENT_KEY = "playback_watched_percent"
        const val INTRO_SKIP_KEY = "playback_intro_skip"
        const val CREDITS_SKIP_KEY = "playback_credits_skip"
        const val PLAYS_NEXT_KEY = "playback_plays_next_episode"
        const val SUBTITLE_SIZE_KEY = "playback_subtitle_size"
        const val SUBTITLE_COLOR_KEY = "playback_subtitle_color"
        const val SUBTITLE_BACKGROUND_KEY = "playback_subtitle_background"
        const val SUBTITLE_POSITION_KEY = "playback_subtitle_position"
        const val PREFERS_HDR10_KEY = "playback_prefers_hdr10"
        const val DOLBY_VISION_KEY_PREFIX = "playback_dolby_vision_"
    }
}
