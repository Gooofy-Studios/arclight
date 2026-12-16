package studio.gooofy.arclight.features.profiles

import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module
import studio.gooofy.arclight.features.profiles.data.DefaultProfileRepository
import studio.gooofy.arclight.features.profiles.data.SodiumPinHasher
import studio.gooofy.arclight.features.profiles.domain.PinHasher
import studio.gooofy.arclight.features.profiles.domain.ProfileRepository
import studio.gooofy.arclight.features.profiles.presentation.EditProfileViewModel
import studio.gooofy.arclight.features.profiles.presentation.PinViewModel
import studio.gooofy.arclight.features.profiles.presentation.ProfilesViewModel

val profilesFeatureModule = module {
    single<PinHasher> { SodiumPinHasher() }
    singleOf(::DefaultProfileRepository) bind ProfileRepository::class
    viewModelOf(::ProfilesViewModel)
    viewModel { params -> PinViewModel(params.get(), get()) }
    viewModel { params -> EditProfileViewModel(params.getOrNull(), get()) }
}
