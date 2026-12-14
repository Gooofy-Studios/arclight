package studio.gooofy.arclight.features.playback

import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackRepository
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.domain.PlaybackReporter
import studio.gooofy.arclight.features.playback.domain.PlaybackRepository
import studio.gooofy.arclight.features.playback.presentation.PlayerViewModel

val playbackFeatureModule = module {
    singleOf(::DefaultPlaybackRepository) bind PlaybackRepository::class
    singleOf(::PlaybackPlanner)
    single { PlaybackReporter(get()) }
    viewModel { params -> PlayerViewModel(params.get(), params.get(), params.get(), get(), get(), get()) }
}
