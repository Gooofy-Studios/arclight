package studio.gooofy.arclight.features.playback.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.domain.AudioLanguageSetting
import studio.gooofy.arclight.features.playback.domain.BufferSize
import studio.gooofy.arclight.features.playback.domain.FrameGuide
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings
import studio.gooofy.arclight.features.playback.domain.PreviewBackground
import studio.gooofy.arclight.features.playback.domain.SkipMode
import studio.gooofy.arclight.features.playback.domain.SubtitleBackground
import studio.gooofy.arclight.features.playback.domain.SubtitleColor
import studio.gooofy.arclight.features.playback.domain.SubtitleLanguageSetting
import studio.gooofy.arclight.features.playback.domain.SubtitleOpacity
import studio.gooofy.arclight.features.playback.domain.SubtitleSize
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
import studio.gooofy.arclight.features.playback.domain.SubtitleTiming
import studio.gooofy.arclight.features.playback.domain.WatchedThreshold

val WatchedThreshold.label: String
    get() = "$percent%"

val BufferSize.label: String
    get() = when {
        megabytes == null -> "Whole video"
        megabytes < MEGABYTES_PER_GIGABYTE -> "$megabytes MB"
        else -> "${megabytes / MEGABYTES_PER_GIGABYTE} GB"
    }

private const val MEGABYTES_PER_GIGABYTE = 1024

val SkipMode.label: String
    get() = name

val AudioLanguageSetting.label: String
    get() = effective?.name ?: deviceOptionLabel

val AudioLanguageSetting.deviceOptionLabel: String
    get() = device?.let { "Device language (${it.name})" } ?: "Device language"

const val SUBTITLES_OFF_LABEL = "Off"
const val SUBTITLE_LANGUAGE_NOTE = "What you pick while watching is remembered for that movie or show, and comes first."

val SubtitleLanguageSetting.label: String
    get() = language?.name ?: SUBTITLES_OFF_LABEL

val SubtitleTiming.label: String
    get() = when (this) {
        SubtitleTiming.Always -> "Always"
        SubtitleTiming.OtherLanguages -> "If needed"
    }

val SubtitleLanguageSetting.timingDetail: String
    get() = when (timing) {
        SubtitleTiming.Always -> "On for every video that has them"
        SubtitleTiming.OtherLanguages -> "Only when the audio isn't in ${language?.name}"
    }

data class EpisodeSettings(val introSkip: SkipMode, val creditsSkip: SkipMode, val playsNextEpisode: Boolean)

private fun PlaybackPreferences.episodeSettings() =
    EpisodeSettings(introSkip.value, creditsSkip.value, playsNextEpisode.value)

sealed interface PlaybackSettingsAction {
    data class SelectAudioLanguage(val language: AudioLanguage?) : PlaybackSettingsAction
    data class SelectWatchedThreshold(val threshold: WatchedThreshold) : PlaybackSettingsAction
    data class SelectIntroSkip(val mode: SkipMode) : PlaybackSettingsAction
    data class SelectCreditsSkip(val mode: SkipMode) : PlaybackSettingsAction
    data class SetPlaysNextEpisode(val enabled: Boolean) : PlaybackSettingsAction
    data class SelectSubtitleStyle(val style: SubtitleStyle) : PlaybackSettingsAction
    data class SelectSubtitleLanguage(val setting: SubtitleLanguageSetting) : PlaybackSettingsAction
    data class SetPrefersHdr10(val enabled: Boolean) : PlaybackSettingsAction
    data class SelectBufferSize(val size: BufferSize) : PlaybackSettingsAction
    data class SetWarnsAwayFromServer(val enabled: Boolean) : PlaybackSettingsAction
    data class SetPlaysTrailersInApp(val enabled: Boolean) : PlaybackSettingsAction
    data class UpdateControls(val controls: PlayerControlSettings) : PlaybackSettingsAction
    data class ToggleFrameGuide(val guide: FrameGuide) : PlaybackSettingsAction
    data class SelectPreviewBackground(val background: PreviewBackground) : PlaybackSettingsAction
}

class PlaybackSettingsViewModel(private val preferences: PlaybackPreferences) : ViewModel() {
    val audioLanguage: StateFlow<AudioLanguageSetting> = preferences.audioLanguage
    val languages: List<AudioLanguage> = AudioLanguage.all
    val watchedThreshold: StateFlow<WatchedThreshold> = preferences.watchedThreshold
    val watchedThresholds: List<WatchedThreshold> = WatchedThreshold.options
    val skipModes: List<SkipMode> = SkipMode.entries
    val episodes: StateFlow<EpisodeSettings> =
        combine(preferences.introSkip, preferences.creditsSkip, preferences.playsNextEpisode) { _, _, _ -> preferences.episodeSettings() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, preferences.episodeSettings())
    val subtitleStyle: StateFlow<SubtitleStyle> = preferences.subtitleStyle
    val subtitleLanguage: StateFlow<SubtitleLanguageSetting> = preferences.subtitleLanguage
    val subtitleTimings: List<SubtitleTiming> = SubtitleTiming.entries
    val prefersHdr10: StateFlow<Boolean> = preferences.prefersHdr10
    val bufferSize: StateFlow<BufferSize> = preferences.bufferSize
    val bufferSizes: List<BufferSize> = BufferSize.options
    val warnsAwayFromServer: StateFlow<Boolean> = preferences.warnsAwayFromServer
    val playsTrailersInApp: StateFlow<Boolean> = preferences.playsTrailersInApp
    val controls: StateFlow<PlayerControlSettings> = preferences.controls
    val subtitleSizes: List<SubtitleSize> = SubtitleSize.entries
    val subtitleColors: List<SubtitleColor> = SubtitleColor.entries
    val subtitleBackgrounds: List<SubtitleBackground> = SubtitleBackground.entries
    val subtitleOpacities: List<SubtitleOpacity> = SubtitleOpacity.options
    val frameGuides: StateFlow<Set<FrameGuide>> = preferences.frameGuides
    val allFrameGuides: List<FrameGuide> = FrameGuide.entries
    val previewBackground: StateFlow<PreviewBackground> = preferences.previewBackground
    val previewBackgrounds: List<PreviewBackground> = PreviewBackground.entries

    fun onAction(action: PlaybackSettingsAction) {
        when (action) {
            is PlaybackSettingsAction.SelectAudioLanguage -> preferences.setAudioLanguage(action.language)
            is PlaybackSettingsAction.SelectWatchedThreshold -> preferences.setWatchedThreshold(action.threshold)
            is PlaybackSettingsAction.SelectIntroSkip -> preferences.setIntroSkip(action.mode)
            is PlaybackSettingsAction.SelectCreditsSkip -> preferences.setCreditsSkip(action.mode)
            is PlaybackSettingsAction.SetPlaysNextEpisode -> preferences.setPlaysNextEpisode(action.enabled)
            is PlaybackSettingsAction.SelectSubtitleStyle -> preferences.setSubtitleStyle(action.style)
            is PlaybackSettingsAction.SelectSubtitleLanguage -> preferences.setSubtitleLanguage(action.setting)
            is PlaybackSettingsAction.SetPrefersHdr10 -> preferences.setPrefersHdr10(action.enabled)
            is PlaybackSettingsAction.SelectBufferSize -> preferences.setBufferSize(action.size)
            is PlaybackSettingsAction.SetWarnsAwayFromServer -> preferences.setWarnsAwayFromServer(action.enabled)
            is PlaybackSettingsAction.SetPlaysTrailersInApp -> preferences.setPlaysTrailersInApp(action.enabled)
            is PlaybackSettingsAction.UpdateControls -> preferences.setControls(action.controls)
            is PlaybackSettingsAction.ToggleFrameGuide -> toggleFrameGuide(action.guide)
            is PlaybackSettingsAction.SelectPreviewBackground -> preferences.setPreviewBackground(action.background)
        }
    }

    private fun toggleFrameGuide(guide: FrameGuide) {
        val shown = preferences.frameGuides.value
        preferences.setFrameGuides(if (guide in shown) shown - guide else shown + guide)
    }
}
