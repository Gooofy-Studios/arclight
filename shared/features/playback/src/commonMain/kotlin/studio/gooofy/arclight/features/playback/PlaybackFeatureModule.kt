package studio.gooofy.arclight.features.playback

import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import studio.gooofy.arclight.core.player.TrackChoiceProvider
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.model.SyncGroup
import studio.gooofy.arclight.core.storage.SyncedSettings
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackPreferences
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackRepository
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.PlaybackReporter
import studio.gooofy.arclight.features.playback.domain.PlaybackRepository
import studio.gooofy.arclight.features.playback.domain.PlannerTrackChoices
import studio.gooofy.arclight.features.playback.domain.SourceNames
import studio.gooofy.arclight.features.playback.presentation.Diagnostics
import studio.gooofy.arclight.features.playback.presentation.MediaInfoViewModel
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.PlayerViewModel

val playbackFeatureModule = module {
    singleOf(::DefaultPlaybackRepository) bind PlaybackRepository::class
    single { PlaybackPlanner(sessionSourceNames(get())) }
    singleOf(::DefaultPlaybackPreferences) bind PlaybackPreferences::class
    single(named<DefaultPlaybackPreferences>()) { SyncedSettings(DefaultPlaybackPreferences.SYNCED_KEYS, SyncGroup.Playback, isPerProfile = true) { get<DefaultPlaybackPreferences>().reload() } }
    single(named(SUBTITLE_SETTINGS)) { SyncedSettings(DefaultPlaybackPreferences.SYNCED_SUBTITLE_KEYS, SyncGroup.Subtitles, isPerProfile = true) { get<DefaultPlaybackPreferences>().reload() } }
    singleOf(::PlannerTrackChoices) bind TrackChoiceProvider::class
    single { PlaybackReporter(get(), libraryChanges = get()) }
    singleOf(::Diagnostics)
    viewModel { params ->
        PlayerViewModel(params.get(), params.get(), params.get(), params.get(), params.get(), get(), get(), get(), get(), get(), get(), get(), get())
    }
    viewModelOf(::PlaybackSettingsViewModel)
    viewModel { params -> MediaInfoViewModel(params.get(), params.get(), params.getOrNull(), params.get(), get(), get(), get()) }
}

private fun sessionSourceNames(sessions: SessionStore) = SourceNames { sourceId -> sessions.sessions.value.firstOrNull { it.sourceId == sourceId }?.name }

private const val SUBTITLE_SETTINGS = "subtitle_settings"
