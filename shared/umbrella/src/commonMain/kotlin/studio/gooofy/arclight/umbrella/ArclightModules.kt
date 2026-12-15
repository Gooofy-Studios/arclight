package studio.gooofy.arclight.umbrella

import org.koin.core.module.Module
import org.koin.dsl.module
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.network.createHttpClient
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.core.storage.SecureStore
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.features.library.libraryFeatureModule
import studio.gooofy.arclight.features.playback.playbackFeatureModule
import studio.gooofy.arclight.features.settings.settingsFeatureModule
import studio.gooofy.arclight.features.sources.sourcesFeatureModule
import studio.gooofy.arclight.sources.emby.EmbyConnector

fun arclightModules(
    client: ClientInfo,
    secureStore: () -> SecureStore,
    preferenceStore: () -> PreferenceStore,
): List<Module> = listOf(
    coreModule(client, secureStore, preferenceStore),
    sourcesFeatureModule,
    libraryFeatureModule,
    playbackFeatureModule,
    settingsFeatureModule,
)

private fun coreModule(client: ClientInfo, secureStore: () -> SecureStore, preferenceStore: () -> PreferenceStore) = module {
    single { client }
    single { ProAccess.Unlocked }
    single { preferenceStore() }
    single { createHttpClient() }
    single { SessionStore(secureStore()) }
    single { SourceConnectors(listOf(EmbyConnector(get(), get()))) }
    single { SourceAccess(get(), get()) }
}
