package studio.gooofy.arclight.features.library

import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel
import studio.gooofy.arclight.features.library.presentation.HomeViewModel

val libraryFeatureModule = module {
    singleOf(::DefaultLibraryRepository) bind LibraryRepository::class
    viewModelOf(::HomeViewModel)
    viewModel { params -> BrowseViewModel(params.get(), params.get(), get()) }
}
