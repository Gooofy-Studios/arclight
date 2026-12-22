package studio.gooofy.arclight.features.sources

import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.features.sources.data.DefaultServerRepository
import studio.gooofy.arclight.features.sources.domain.ServerRepository
import studio.gooofy.arclight.features.sources.presentation.AddServerViewModel
import studio.gooofy.arclight.features.sources.presentation.ServerSettingsViewModel

val sourcesFeatureModule = module {
    single<ServerRepository> { DefaultServerRepository(get(), get(), get<ClientInfo>().isDebugBuild, get(), get()) }
    viewModelOf(::AddServerViewModel)
    viewModel { params -> ServerSettingsViewModel(params.get(), get()) }
}
