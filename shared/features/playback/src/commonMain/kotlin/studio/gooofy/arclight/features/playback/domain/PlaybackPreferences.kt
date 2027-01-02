package studio.gooofy.arclight.features.playback.domain

import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId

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

    val subtitleLanguage: StateFlow<SubtitleLanguageSetting>

    val prefersHdr10: StateFlow<Boolean>

    val controls: StateFlow<PlayerControlSettings>

    val tvOutput: StateFlow<TvOutputSettings>

    val bufferSize: StateFlow<BufferSize>

    val warnsAwayFromServer: StateFlow<Boolean>

    val playsTrailersInApp: StateFlow<Boolean>

    val frameGuides: StateFlow<Set<FrameGuide>>

    val previewBackground: StateFlow<PreviewBackground>

    fun setAudioLanguage(language: AudioLanguage?)
    fun setWatchedThreshold(threshold: WatchedThreshold)
    fun setIntroSkip(mode: SkipMode)
    fun setCreditsSkip(mode: SkipMode)
    fun setPlaysNextEpisode(enabled: Boolean)
    fun setSubtitleStyle(style: SubtitleStyle)
    fun setSubtitleLanguage(setting: SubtitleLanguageSetting)
    fun setPrefersHdr10(enabled: Boolean)
    fun setControls(controls: PlayerControlSettings)
    fun setTvOutput(settings: TvOutputSettings)
    fun setBufferSize(size: BufferSize)
    fun setWarnsAwayFromServer(enabled: Boolean)
    fun setPlaysTrailersInApp(enabled: Boolean)
    fun setFrameGuides(guides: Set<FrameGuide>)
    fun setPreviewBackground(background: PreviewBackground)
    fun dolbyVisionChoice(sourceId: SourceId, itemId: ItemId): DolbyVisionChoice
    fun setDolbyVisionChoice(sourceId: SourceId, itemId: ItemId, choice: DolbyVisionChoice)
    fun rememberedVersion(titleKey: String): VersionKey?
    fun setRememberedVersion(titleKey: String, version: VersionKey?)
    fun rememberedSubtitle(titleKey: String): SubtitleChoice?
    fun setRememberedSubtitle(titleKey: String, choice: SubtitleChoice)
}
