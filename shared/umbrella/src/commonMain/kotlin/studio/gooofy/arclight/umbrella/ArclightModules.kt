package studio.gooofy.arclight.umbrella

import kotlinx.coroutines.flow.map
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import studio.gooofy.arclight.core.model.AccountLinking
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.CombinedDiscovery
import studio.gooofy.arclight.core.model.ServerDiscovery
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.network.createHttpClient
import studio.gooofy.arclight.core.network.currentLocalSubnet
import studio.gooofy.arclight.core.player.LibraryChanges
import studio.gooofy.arclight.core.storage.ActiveProfile
import studio.gooofy.arclight.core.storage.ConnectionResolver
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.core.storage.ProfileStore
import studio.gooofy.arclight.core.storage.SecureStore
import studio.gooofy.arclight.core.storage.ServerNetwork
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.core.storage.SubnetDiscovery
import studio.gooofy.arclight.core.storage.SyncedPreferenceStore
import studio.gooofy.arclight.core.storage.SyncedSecrets
import studio.gooofy.arclight.core.storage.SyncedSettings
import studio.gooofy.arclight.features.account.accountFeatureModule
import studio.gooofy.arclight.features.account.data.AccountServer
import studio.gooofy.arclight.features.cast.castFeatureModule
import studio.gooofy.arclight.features.cast.domain.NearbyNetwork
import studio.gooofy.arclight.features.library.libraryFeatureModule
import studio.gooofy.arclight.features.playback.playbackFeatureModule
import studio.gooofy.arclight.features.pro.domain.StoreBilling
import studio.gooofy.arclight.features.pro.proFeatureModule
import studio.gooofy.arclight.features.profiles.profilesFeatureModule
import studio.gooofy.arclight.features.settings.domain.AppearanceRepository
import studio.gooofy.arclight.features.settings.settingsFeatureModule
import studio.gooofy.arclight.features.sources.sourcesFeatureModule
import studio.gooofy.arclight.features.trakt.traktFeatureModule
import studio.gooofy.arclight.sources.emby.EmbyConnector
import studio.gooofy.arclight.sources.emby.embyDiscovery
import studio.gooofy.arclight.sources.jellyfin.JellyfinConnector
import studio.gooofy.arclight.sources.jellyfin.jellyfinDiscovery
import studio.gooofy.arclight.sources.plex.PlexAccount
import studio.gooofy.arclight.sources.plex.PlexConnector

fun arclightModules(
    client: ClientInfo,
    secureStore: () -> SecureStore,
    preferenceStore: () -> PreferenceStore,
    billing: StoreBilling?,
    accountServer: AccountServer?,
    nearbyNetwork: () -> NearbyNetwork,
    traktClientId: String,
): List<Module> = listOf(
    coreModule(client, secureStore, preferenceStore),
    proFeatureModule(billing),
    accountFeatureModule(accountServer),
    sourcesFeatureModule,
    libraryFeatureModule,
    playbackFeatureModule,
    settingsFeatureModule,
    profilesFeatureModule,
    castFeatureModule(nearbyNetwork),
    traktFeatureModule(traktClientId) { get<AppearanceRepository>().settings.map { it.showsOnlineRatings } },
)

private fun coreModule(client: ClientInfo, secureStore: () -> SecureStore, preferenceStore: () -> PreferenceStore) = module {
    val rawPreferences by lazy(preferenceStore)
    val broadcast = CombinedDiscovery(listOf(embyDiscovery(), jellyfinDiscovery()))
    single { client }
    single {
        SyncedPreferenceStore(
            store = rawPreferences,
            syncedKeys = { getAll<SyncedSettings>().flatMapTo(mutableSetOf()) { it.keys } },
            profileKeys = { getAll<SyncedSettings>().filter { it.isPerProfile }.flatMapTo(mutableSetOf()) { it.keys } },
            activeProfile = { get<ProfileStore>().active.id },
        )
    } bind PreferenceStore::class
    single { ProfileStore(rawPreferences) { get<SyncedPreferenceStore>().edits } }
    single { secureStore() }
    single { createHttpClient() }
    single { SessionStore(get(), get(), get<SyncedPreferenceStore>().edits) }
    single { SyncedSecrets(get(), get<SyncedPreferenceStore>().edits) }
    single { ActiveProfile(get(), get()) { getAll() } }
    single { PlexAccount(get(), get()) } bind AccountLinking::class
    single { SourceConnectors(listOf(EmbyConnector(get(), get()), JellyfinConnector(get(), get()), PlexConnector(get(), get(), get()))) }
    single<ServerDiscovery> { CombinedDiscovery(listOf(broadcast, SubnetDiscovery(get(), ::currentLocalSubnet))) }
    single { ConnectionResolver(get(), get(), get()) }
    single { LibraryChanges() }
    single { SourceAccess(get(), get()) }
    single { ServerNetwork(broadcast, ::currentLocalSubnet, rawPreferences) }
    single { AppResume(get(), get(), get(), get()) }
}
