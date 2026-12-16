package studio.gooofy.arclight.features.settings

import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import studio.gooofy.arclight.core.storage.SyncedSettings
import studio.gooofy.arclight.features.settings.data.DefaultAppearanceRepository
import studio.gooofy.arclight.features.settings.domain.AppearanceRepository
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel

val settingsFeatureModule = module {
    singleOf(::DefaultAppearanceRepository) bind AppearanceRepository::class
    single(named<DefaultAppearanceRepository>()) { SyncedSettings(DefaultAppearanceRepository.SYNCED_KEYS) { get<DefaultAppearanceRepository>().reload() } }
    viewModelOf(::AppearanceViewModel)
}
