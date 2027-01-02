package studio.gooofy.arclight.features.playback.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.features.playback.domain.DolbyVisionChoice
import studio.gooofy.arclight.features.playback.domain.FrameGuide
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.features.playback.domain.AudioLanguage
import studio.gooofy.arclight.features.playback.domain.AudioLanguageSetting
import studio.gooofy.arclight.features.playback.domain.BufferSize
import studio.gooofy.arclight.features.playback.domain.HoldSpeed
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings
import studio.gooofy.arclight.features.playback.domain.PreviewBackground
import studio.gooofy.arclight.features.playback.domain.SkipMode
import studio.gooofy.arclight.features.playback.domain.SubtitleBackground
import studio.gooofy.arclight.features.playback.domain.SubtitleChoice
import studio.gooofy.arclight.features.playback.domain.SubtitleColor
import studio.gooofy.arclight.features.playback.domain.SubtitleLanguageSetting
import studio.gooofy.arclight.features.playback.domain.SubtitleOpacity
import studio.gooofy.arclight.features.playback.domain.SubtitlePosition
import studio.gooofy.arclight.features.playback.domain.SubtitleSize
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
import studio.gooofy.arclight.features.playback.domain.SubtitleTiming
import studio.gooofy.arclight.features.playback.domain.TvOutputSettings
import studio.gooofy.arclight.features.playback.domain.VersionKey
import studio.gooofy.arclight.features.playback.domain.WatchedThreshold

class DefaultPlaybackPreferences(private val store: PreferenceStore, private val client: ClientInfo) : PlaybackPreferences {
    private val _audioLanguage = MutableStateFlow(storedAudioLanguage())
    private val _watchedThreshold = MutableStateFlow(storedWatchedThreshold())
    private val _introSkip = MutableStateFlow(skipMode(INTRO_SKIP_KEY))
    private val _creditsSkip = MutableStateFlow(skipMode(CREDITS_SKIP_KEY))
    private val _playsNextEpisode = MutableStateFlow(storedPlaysNextEpisode())
    private val _subtitleStyle = MutableStateFlow(storedSubtitleStyle())

    override val audioLanguage: StateFlow<AudioLanguageSetting> = _audioLanguage.asStateFlow()
    override val watchedThreshold: StateFlow<WatchedThreshold> = _watchedThreshold.asStateFlow()
    override val introSkip: StateFlow<SkipMode> = _introSkip.asStateFlow()
    override val creditsSkip: StateFlow<SkipMode> = _creditsSkip.asStateFlow()
    override val playsNextEpisode: StateFlow<Boolean> = _playsNextEpisode.asStateFlow()
    override val subtitleStyle: StateFlow<SubtitleStyle> = _subtitleStyle.asStateFlow()

    private val _subtitleLanguage = MutableStateFlow(storedSubtitleLanguage())
    override val subtitleLanguage: StateFlow<SubtitleLanguageSetting> = _subtitleLanguage.asStateFlow()
    private val _prefersHdr10 = MutableStateFlow(storedPrefersHdr10())
    override val prefersHdr10: StateFlow<Boolean> = _prefersHdr10.asStateFlow()
    private val _tvOutput = MutableStateFlow(storedTvOutput())
    override val tvOutput: StateFlow<TvOutputSettings> = _tvOutput.asStateFlow()
    private val _bufferSize = MutableStateFlow(storedBufferSize())
    override val bufferSize: StateFlow<BufferSize> = _bufferSize.asStateFlow()
    private val _warnsAwayFromServer = MutableStateFlow(storedWarnsAwayFromServer())
    override val warnsAwayFromServer: StateFlow<Boolean> = _warnsAwayFromServer.asStateFlow()
    private val _playsTrailersInApp = MutableStateFlow(storedFlag(TRAILERS_IN_APP_KEY))
    override val playsTrailersInApp: StateFlow<Boolean> = _playsTrailersInApp.asStateFlow()
    private val _frameGuides = MutableStateFlow(storedFrameGuides())
    override val frameGuides: StateFlow<Set<FrameGuide>> = _frameGuides.asStateFlow()
    private val _previewBackground = MutableStateFlow(storedPreviewBackground())
    override val previewBackground: StateFlow<PreviewBackground> = _previewBackground.asStateFlow()

    private val _controls = MutableStateFlow(storedControls())
    override val controls: StateFlow<PlayerControlSettings> = _controls.asStateFlow()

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
        store.putString(SUBTITLE_BOX_OPACITY_KEY, style.boxOpacity.percent.toString())
        store.putString(SUBTITLE_POSITION_KEY, style.position.percent.toString())
        _subtitleStyle.value = style
    }

    override fun setSubtitleLanguage(setting: SubtitleLanguageSetting) {
        store.putString(SUBTITLE_LANGUAGE_KEY, setting.language?.code.orEmpty())
        store.putString(SUBTITLE_TIMING_KEY, setting.timing.name)
        _subtitleLanguage.value = setting
    }

    override fun setPrefersHdr10(enabled: Boolean) {
        store.putString(PREFERS_HDR10_KEY, enabled.toString())
        _prefersHdr10.value = enabled
    }

    override fun setTvOutput(settings: TvOutputSettings) {
        store.putString(MATCHES_FRAME_RATE_KEY, settings.matchesFrameRate.toString())
        store.putString(SENDS_ORIGINAL_SOUND_KEY, settings.sendsOriginalSound.toString())
        _tvOutput.value = settings
    }

    override fun setBufferSize(size: BufferSize) {
        store.putString(BUFFER_SIZE_KEY, size.megabytes.toString())
        _bufferSize.value = size
    }

    override fun setWarnsAwayFromServer(enabled: Boolean) {
        store.putString(WARNS_AWAY_KEY, enabled.toString())
        _warnsAwayFromServer.value = enabled
    }

    override fun setPlaysTrailersInApp(enabled: Boolean) {
        store.putString(TRAILERS_IN_APP_KEY, enabled.toString())
        _playsTrailersInApp.value = enabled
    }

    override fun setFrameGuides(guides: Set<FrameGuide>) {
        store.putString(FRAME_GUIDES_KEY, guides.joinToString(FIELD) { it.name })
        _frameGuides.value = guides
    }

    override fun setPreviewBackground(background: PreviewBackground) {
        store.putString(PREVIEW_BACKGROUND_KEY, background.name)
        _previewBackground.value = background
    }

    override fun setControls(controls: PlayerControlSettings) {
        store.putString(EPISODE_BUTTONS_KEY, controls.showsEpisodeButtons.toString())
        store.putString(SKIP_BUTTONS_KEY, controls.showsSkipButtons.toString())
        store.putString(SKIP_SECONDS_KEY, controls.skipSeconds.toString())
        store.putString(DOUBLE_TAP_KEY, controls.doubleTapSkips.toString())
        store.putString(SWIPE_KEY, controls.swipeAdjusts.toString())
        store.putString(SWIPE_SEEK_KEY, controls.swipeSeeks.toString())
        store.putString(HOLD_SPEED_KEY, controls.holdSpeed.name)
        store.putString(DOWNLOAD_SPEED_KEY, controls.showsDownloadSpeed.toString())
        store.putString(BOOST_VOLUME_KEY, controls.boostsVolume.toString())
        store.putString(STANDBY_KEY, if (controls.standbySeconds == PlayerControlSettings.NEVER) false.toString() else controls.standbySeconds.toString())
        store.putString(SCREEN_OFF_KEY, controls.screenOffMinutes.toString())
        _controls.value = controls
    }

    override fun dolbyVisionChoice(sourceId: SourceId, itemId: ItemId): DolbyVisionChoice =
        stored(dolbyVisionKey(sourceId, itemId)) ?: DolbyVisionChoice.Default

    override fun setDolbyVisionChoice(sourceId: SourceId, itemId: ItemId, choice: DolbyVisionChoice) {
        store.putString(dolbyVisionKey(sourceId, itemId), choice.name)
    }

    override fun rememberedVersion(titleKey: String): VersionKey? = storedRememberedVersions()[titleKey]

    override fun setRememberedVersion(titleKey: String, version: VersionKey?) {
        val versions = storedRememberedVersions().let { if (version == null) it - titleKey else it + (titleKey to version) }
        store.putString(REMEMBERED_VERSIONS_KEY, versions.entries.joinToString(LINE) { (key, value) -> listOf(key, value.sourceId.value, value.versionId.value).joinToString(FIELD) })
    }

    private fun storedRememberedVersions(): Map<String, VersionKey> =
        store.getString(REMEMBERED_VERSIONS_KEY).orEmpty().split(LINE).mapNotNull { line ->
            val fields = line.split(FIELD)
            if (fields.size == REMEMBERED_FIELDS) fields[0] to VersionKey(SourceId(fields[1]), VersionId(fields[2])) else null
        }.toMap()

    override fun rememberedSubtitle(titleKey: String): SubtitleChoice? =
        rememberedSubtitleLines().firstOrNull { it.first() == titleKey }?.let { (_, kind, language, title) ->
            if (kind == SUBTITLE_OFF) SubtitleChoice.Off
            else SubtitleChoice.Track(language.ifEmpty { null }, title.ifEmpty { null }, isForced = kind == SUBTITLE_FORCED)
        }

    override fun setRememberedSubtitle(titleKey: String, choice: SubtitleChoice) {
        val fields = when (choice) {
            SubtitleChoice.Off -> listOf(titleKey, SUBTITLE_OFF, "", "")
            is SubtitleChoice.Track -> listOf(titleKey, if (choice.isForced) SUBTITLE_FORCED else SUBTITLE_FULL, choice.language.orEmpty(), choice.title.orEmpty())
        }
        val line = fields.map { it.replace(SEPARATORS, " ") }
        val lines = rememberedSubtitleLines().filterNot { it.first() == titleKey } + listOf(line)
        store.putString(REMEMBERED_SUBTITLES_KEY, lines.takeLast(MAX_REMEMBERED_SUBTITLES).joinToString(LINE) { it.joinToString(FIELD) })
    }

    private fun rememberedSubtitleLines(): List<List<String>> =
        store.getString(REMEMBERED_SUBTITLES_KEY).orEmpty().split(LINE).map { it.split(FIELD) }.filter { it.size == REMEMBERED_SUBTITLE_FIELDS }

    fun reload() {
        _subtitleLanguage.value = storedSubtitleLanguage()
        _audioLanguage.value = storedAudioLanguage()
        _watchedThreshold.value = storedWatchedThreshold()
        _introSkip.value = skipMode(INTRO_SKIP_KEY)
        _creditsSkip.value = skipMode(CREDITS_SKIP_KEY)
        _playsNextEpisode.value = storedPlaysNextEpisode()
        _subtitleStyle.value = storedSubtitleStyle()
        _prefersHdr10.value = storedPrefersHdr10()
        _tvOutput.value = storedTvOutput()
        _bufferSize.value = storedBufferSize()
        _warnsAwayFromServer.value = storedWarnsAwayFromServer()
        _playsTrailersInApp.value = storedFlag(TRAILERS_IN_APP_KEY)
        _controls.value = storedControls()
        _frameGuides.value = storedFrameGuides()
        _previewBackground.value = storedPreviewBackground()
    }

    private fun storedAudioLanguage() =
        AudioLanguageSetting(chosen = AudioLanguage.find(store.getString(AUDIO_LANGUAGE_KEY)), device = AudioLanguage.find(client.languageCode))

    private fun storedWatchedThreshold() =
        WatchedThreshold.options.firstOrNull { it.percent.toString() == store.getString(WATCHED_PERCENT_KEY) } ?: WatchedThreshold.Default

    private fun storedPlaysNextEpisode() = storedFlag(PLAYS_NEXT_KEY)

    private fun storedSubtitleStyle() = SubtitleStyle(
        size = stored(SUBTITLE_SIZE_KEY) ?: SubtitleSize.Medium,
        color = stored(SUBTITLE_COLOR_KEY) ?: SubtitleColor.White,
        background = stored(SUBTITLE_BACKGROUND_KEY) ?: SubtitleBackground.None,
        boxOpacity = SubtitleOpacity.options.firstOrNull { it.percent.toString() == store.getString(SUBTITLE_BOX_OPACITY_KEY) } ?: SubtitleOpacity.Default,
        position = SubtitlePosition.options.firstOrNull { it.percent.toString() == store.getString(SUBTITLE_POSITION_KEY) } ?: SubtitlePosition.Default,
    )

    private fun storedSubtitleLanguage() = SubtitleLanguageSetting(
        language = AudioLanguage.find(store.getString(SUBTITLE_LANGUAGE_KEY)),
        timing = stored(SUBTITLE_TIMING_KEY) ?: SubtitleTiming.Always,
    )

    private fun storedFrameGuides(): Set<FrameGuide> {
        val shown = store.getString(FRAME_GUIDES_KEY)?.split(FIELD)?.toSet() ?: return setOf(FrameGuide.Widescreen)
        return FrameGuide.entries.filter { it.name in shown }.toSet()
    }

    private fun storedPreviewBackground() = stored(PREVIEW_BACKGROUND_KEY) ?: PreviewBackground.Black

    private fun storedPrefersHdr10() = store.getString(PREFERS_HDR10_KEY) == true.toString()

    private fun storedTvOutput() = TvOutputSettings(
        matchesFrameRate = storedFlag(MATCHES_FRAME_RATE_KEY),
        sendsOriginalSound = storedFlag(SENDS_ORIGINAL_SOUND_KEY),
    )

    private fun storedBufferSize() =
        BufferSize.options.firstOrNull { it.megabytes.toString() == store.getString(BUFFER_SIZE_KEY) } ?: BufferSize.Default

    private fun storedWarnsAwayFromServer() = store.getString(WARNS_AWAY_KEY) != false.toString()

    private fun storedControls() = PlayerControlSettings(
        showsEpisodeButtons = storedFlag(EPISODE_BUTTONS_KEY),
        showsSkipButtons = storedFlag(SKIP_BUTTONS_KEY),
        skipSeconds = storedOption(SKIP_SECONDS_KEY, PlayerControlSettings.SKIP_OPTIONS) ?: PlayerControlSettings.DEFAULT_SKIP_SECONDS,
        doubleTapSkips = storedFlag(DOUBLE_TAP_KEY),
        swipeAdjusts = storedFlag(SWIPE_KEY),
        swipeSeeks = storedFlag(SWIPE_SEEK_KEY),
        holdSpeed = stored(HOLD_SPEED_KEY) ?: HoldSpeed.Twice,
        showsDownloadSpeed = storedFlag(DOWNLOAD_SPEED_KEY),
        boostsVolume = store.getString(BOOST_VOLUME_KEY) == true.toString(),
        standbySeconds = storedStandbySeconds(),
        screenOffMinutes = storedOption(SCREEN_OFF_KEY, PlayerControlSettings.SCREEN_OFF_OPTIONS) ?: PlayerControlSettings.DEFAULT_SCREEN_OFF_MINUTES,
    )

    private fun storedStandbySeconds(): Int {
        if (!storedFlag(STANDBY_KEY)) return PlayerControlSettings.NEVER
        return storedOption(STANDBY_KEY, PlayerControlSettings.STANDBY_OPTIONS) ?: PlayerControlSettings.DEFAULT_STANDBY_SECONDS
    }

    private fun storedOption(key: String, options: List<Int>): Int? = store.getString(key)?.toIntOrNull()?.takeIf { it in options }

    private fun storedFlag(key: String) = store.getString(key) != false.toString()

    private fun dolbyVisionKey(sourceId: SourceId, itemId: ItemId) = "$DOLBY_VISION_KEY_PREFIX${sourceId.value}_${itemId.value}"

    private fun skipMode(key: String): SkipMode = stored(key) ?: SkipMode.Ask

    private inline fun <reified T : Enum<T>> stored(key: String): T? = enumValues<T>().firstOrNull { it.name == store.getString(key) }

    companion object {
        private const val AUDIO_LANGUAGE_KEY = "playback_audio_language"
        private const val WATCHED_PERCENT_KEY = "playback_watched_percent"
        private const val INTRO_SKIP_KEY = "playback_intro_skip"
        private const val CREDITS_SKIP_KEY = "playback_credits_skip"
        private const val PLAYS_NEXT_KEY = "playback_plays_next_episode"
        private const val SUBTITLE_SIZE_KEY = "playback_subtitle_size"
        private const val SUBTITLE_COLOR_KEY = "playback_subtitle_color"
        private const val SUBTITLE_BACKGROUND_KEY = "playback_subtitle_background"
        private const val SUBTITLE_POSITION_KEY = "playback_subtitle_position"
        private const val SUBTITLE_BOX_OPACITY_KEY = "playback_subtitle_box_opacity"
        private const val SUBTITLE_LANGUAGE_KEY = "playback_subtitle_language"
        private const val SUBTITLE_TIMING_KEY = "playback_subtitle_timing"
        private const val REMEMBERED_SUBTITLES_KEY = "playback_remembered_subtitles"
        private const val PREFERS_HDR10_KEY = "playback_prefers_hdr10"
        private const val MATCHES_FRAME_RATE_KEY = "playback_tv_matches_frame_rate"
        private const val SENDS_ORIGINAL_SOUND_KEY = "playback_tv_sends_original_sound"
        private const val BUFFER_SIZE_KEY = "playback_buffer_size"
        private const val WARNS_AWAY_KEY = "playback_warns_away_from_server"
        private const val TRAILERS_IN_APP_KEY = "playback_trailers_in_app"
        private const val EPISODE_BUTTONS_KEY = "playback_controls_episode_buttons"
        private const val SKIP_BUTTONS_KEY = "playback_controls_skip_buttons"
        private const val SKIP_SECONDS_KEY = "playback_controls_skip_seconds"
        private const val DOUBLE_TAP_KEY = "playback_controls_double_tap"
        private const val SWIPE_KEY = "playback_controls_swipe"
        private const val SWIPE_SEEK_KEY = "playback_controls_swipe_seek"
        private const val HOLD_SPEED_KEY = "playback_controls_hold_speed"
        private const val DOWNLOAD_SPEED_KEY = "playback_controls_download_speed"
        private const val BOOST_VOLUME_KEY = "playback_controls_boost_volume"
        private const val STANDBY_KEY = "playback_controls_pause_screen"
        private const val SCREEN_OFF_KEY = "playback_controls_screen_off"
        private const val DOLBY_VISION_KEY_PREFIX = "playback_dolby_vision_"
        private const val REMEMBERED_VERSIONS_KEY = "playback_remembered_versions"
        private const val FRAME_GUIDES_KEY = "playback_frame_guides"
        private const val PREVIEW_BACKGROUND_KEY = "playback_subtitle_preview_background"
        private const val LINE = "\n"
        private const val FIELD = "\t"
        private val SEPARATORS = Regex("[\\t\\r\\n]")
        private const val REMEMBERED_FIELDS = 3
        private const val REMEMBERED_SUBTITLE_FIELDS = 4
        private const val MAX_REMEMBERED_SUBTITLES = 500
        private const val SUBTITLE_OFF = "off"
        private const val SUBTITLE_FULL = "full"
        private const val SUBTITLE_FORCED = "forced"

        val SYNCED_KEYS = setOf(
            AUDIO_LANGUAGE_KEY, WATCHED_PERCENT_KEY, INTRO_SKIP_KEY, CREDITS_SKIP_KEY, PLAYS_NEXT_KEY,
            PREFERS_HDR10_KEY,
            EPISODE_BUTTONS_KEY, SKIP_BUTTONS_KEY, SKIP_SECONDS_KEY, DOUBLE_TAP_KEY, SWIPE_KEY, SWIPE_SEEK_KEY, HOLD_SPEED_KEY, DOWNLOAD_SPEED_KEY, BOOST_VOLUME_KEY,
            STANDBY_KEY, SCREEN_OFF_KEY,
            TRAILERS_IN_APP_KEY, REMEMBERED_VERSIONS_KEY,
        )

        val SYNCED_SUBTITLE_KEYS = setOf(
            SUBTITLE_SIZE_KEY, SUBTITLE_COLOR_KEY, SUBTITLE_BACKGROUND_KEY, SUBTITLE_POSITION_KEY, SUBTITLE_BOX_OPACITY_KEY,
            SUBTITLE_LANGUAGE_KEY, SUBTITLE_TIMING_KEY, REMEMBERED_SUBTITLES_KEY,
        )
    }
}
