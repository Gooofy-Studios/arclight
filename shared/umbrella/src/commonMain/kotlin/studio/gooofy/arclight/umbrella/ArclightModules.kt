package studio.gooofy.arclight.umbrella

import com.russhwolf.settings.Settings
import org.koin.core.module.Module
import org.koin.dsl.module
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.network.createHttpClient
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.features.library.libraryFeatureModule
import studio.gooofy.arclight.features.playback.playbackFeatureModule
import studio.gooofy.arclight.features.sources.sourcesFeatureModule
import studio.gooofy.arclight.sources.emby.EmbyConnector

fun arclightModules(client: ClientInfo, secureSettings: () -> Settings): List<Module> = listOf(
    coreModule(client, secureSettings),
    sourcesFeatureModule,
    libraryFeatureModule,
    playbackFeatureModule,
)

private fun coreModule(client: ClientInfo, secureSettings: () -> Settings) = module {
    single { client }
    single { createHttpClient() }
    single { SessionStore(secureSettings()) }
    single { SourceConnectors(listOf(EmbyConnector(get(), get()))) }
    single { SourceAccess(get(), get()) }
}
