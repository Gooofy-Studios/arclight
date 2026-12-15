package studio.gooofy.arclight.features.library

import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.data.DefaultSearchHistory
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.LibrarySorts
import studio.gooofy.arclight.features.library.domain.SearchHistory
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel
import studio.gooofy.arclight.features.library.presentation.DetailViewModel
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.PlaylistViewModel
import studio.gooofy.arclight.features.library.presentation.SearchViewModel

val libraryFeatureModule = module {
    singleOf(::DefaultLibraryRepository) bind LibraryRepository::class
    singleOf(::DefaultSearchHistory) bind SearchHistory::class
    viewModelOf(::HomeViewModel)
    viewModelOf(::SearchViewModel)
    singleOf(::LibrarySorts)
    viewModel { params -> BrowseViewModel(params.get(), get(), get()) }
    viewModel { params -> DetailViewModel(params.get(), params.get(), params.get(), get(), get()) }
    viewModel { params -> PlaylistViewModel(params.get(), params.get(), get()) }
}
