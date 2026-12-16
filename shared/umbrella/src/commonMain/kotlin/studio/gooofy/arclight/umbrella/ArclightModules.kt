package studio.gooofy.arclight.umbrella

import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ServerDiscovery
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.network.createHttpClient
import studio.gooofy.arclight.core.storage.ConnectionResolver
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.core.storage.SecureStore
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.core.storage.SyncedPreferenceStore
import studio.gooofy.arclight.core.storage.SyncedSettings
import studio.gooofy.arclight.features.account.accountFeatureModule
import studio.gooofy.arclight.features.account.data.AccountServer
import studio.gooofy.arclight.features.library.libraryFeatureModule
import studio.gooofy.arclight.features.playback.playbackFeatureModule
import studio.gooofy.arclight.features.pro.domain.StoreBilling
import studio.gooofy.arclight.features.pro.proFeatureModule
import studio.gooofy.arclight.features.settings.settingsFeatureModule
import studio.gooofy.arclight.features.sources.sourcesFeatureModule
import studio.gooofy.arclight.sources.emby.EmbyConnector
import studio.gooofy.arclight.sources.emby.EmbyDiscovery

fun arclightModules(
    client: ClientInfo,
    secureStore: () -> SecureStore,
    preferenceStore: () -> PreferenceStore,
    billing: StoreBilling?,
    accountServer: AccountServer?,
): List<Module> = listOf(
    coreModule(client, secureStore, preferenceStore),
    proFeatureModule(billing),
    accountFeatureModule(accountServer),
    sourcesFeatureModule,
    libraryFeatureModule,
    playbackFeatureModule,
    settingsFeatureModule,
)

private fun coreModule(client: ClientInfo, secureStore: () -> SecureStore, preferenceStore: () -> PreferenceStore) = module {
    single { client }
    single { SyncedPreferenceStore(preferenceStore()) { getAll<SyncedSettings>().flatMapTo(mutableSetOf()) { it.keys } } } bind PreferenceStore::class
    single { secureStore() }
    single { createHttpClient() }
    single { SessionStore(get(), get<SyncedPreferenceStore>().edits) }
    single { SourceConnectors(listOf(EmbyConnector(get(), get()))) }
    single<ServerDiscovery> { EmbyDiscovery() }
    single { ConnectionResolver(get(), get()) }
    single { SourceAccess(get(), get()) }
    single { AppResume(get(), get()) }
}
