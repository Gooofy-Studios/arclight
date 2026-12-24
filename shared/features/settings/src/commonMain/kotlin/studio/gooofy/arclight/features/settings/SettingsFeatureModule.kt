package studio.gooofy.arclight.features.settings

import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import studio.gooofy.arclight.core.model.SyncGroup
import studio.gooofy.arclight.core.storage.SyncedSettings
import studio.gooofy.arclight.features.settings.data.DefaultAppearanceRepository
import studio.gooofy.arclight.features.settings.domain.AppearanceRepository
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel

val settingsFeatureModule = module {
    singleOf(::DefaultAppearanceRepository) bind AppearanceRepository::class
    single(named<DefaultAppearanceRepository>()) { SyncedSettings(DefaultAppearanceRepository.SYNCED_KEYS, SyncGroup.Appearance) { get<DefaultAppearanceRepository>().reload() } }
    single(named(HOME_SETTINGS)) { SyncedSettings(DefaultAppearanceRepository.SYNCED_HOME_KEYS, SyncGroup.Home) { get<DefaultAppearanceRepository>().reload() } }
    viewModelOf(::AppearanceViewModel)
}

private const val HOME_SETTINGS = "home_settings"
