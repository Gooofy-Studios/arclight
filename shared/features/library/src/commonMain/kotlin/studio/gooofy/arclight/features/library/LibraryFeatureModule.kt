package studio.gooofy.arclight.features.library

import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import studio.gooofy.arclight.core.model.SyncGroup
import studio.gooofy.arclight.core.storage.SyncedSettings
import studio.gooofy.arclight.features.library.data.DefaultHomeLayoutRepository
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.data.DefaultPickedArtwork
import studio.gooofy.arclight.features.library.data.DefaultSearchHistory
import studio.gooofy.arclight.features.library.data.DefaultUnifiedLibraryRepository
import studio.gooofy.arclight.features.library.data.ServerTitles
import studio.gooofy.arclight.features.library.data.UnifiedCopyFinder
import studio.gooofy.arclight.features.library.domain.UnifiedLibraryRepository
import studio.gooofy.arclight.features.library.domain.UnifiedTitles
import studio.gooofy.arclight.features.library.presentation.UnifiedLibraryViewModel
import studio.gooofy.arclight.core.player.PickedArtwork
import studio.gooofy.arclight.core.player.TitleCopyFinder
import studio.gooofy.arclight.features.library.domain.HomeLayoutRepository
import studio.gooofy.arclight.features.library.domain.HomeReadiness
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.LibrarySorts
import studio.gooofy.arclight.features.library.domain.ListedTitles
import studio.gooofy.arclight.features.library.domain.SearchHistory
import studio.gooofy.arclight.features.library.presentation.AddHomeRowViewModel
import studio.gooofy.arclight.features.library.presentation.BrowseViewModel
import studio.gooofy.arclight.features.library.presentation.CollectionViewModel
import studio.gooofy.arclight.features.library.presentation.DetailViewModel
import studio.gooofy.arclight.features.library.presentation.FavoritesViewModel
import studio.gooofy.arclight.features.library.presentation.HomeLayoutViewModel
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.ItemMenuViewModel
import studio.gooofy.arclight.features.library.presentation.LibraryTabViewModel
import studio.gooofy.arclight.features.library.presentation.PersonViewModel
import studio.gooofy.arclight.features.library.presentation.PlaylistViewModel
import studio.gooofy.arclight.features.library.presentation.SearchViewModel
import studio.gooofy.arclight.features.library.presentation.TitleListViewModel

val libraryFeatureModule = module {
    single { ServerTitles(get(), get()) }
    singleOf(::DefaultPickedArtwork) bind PickedArtwork::class
    singleOf(::DefaultLibraryRepository) bind LibraryRepository::class
    singleOf(::DefaultSearchHistory) bind SearchHistory::class
    singleOf(::DefaultHomeLayoutRepository) bind HomeLayoutRepository::class
    singleOf(::DefaultUnifiedLibraryRepository) bind UnifiedLibraryRepository::class
    single(named<DefaultUnifiedLibraryRepository>()) { SyncedSettings(DefaultUnifiedLibraryRepository.SYNCED_KEYS, SyncGroup.Servers, isPerProfile = true) { get<DefaultUnifiedLibraryRepository>().reload() } }
    singleOf(::UnifiedTitles)
    singleOf(::ListedTitles)
    singleOf(::HomeReadiness)
    singleOf(::UnifiedCopyFinder) bind TitleCopyFinder::class
    viewModelOf(::UnifiedLibraryViewModel)
    single(named<DefaultHomeLayoutRepository>()) { SyncedSettings(DefaultHomeLayoutRepository.SYNCED_KEYS, SyncGroup.Home, isPerProfile = true) { get<DefaultHomeLayoutRepository>().reload() } }
    viewModelOf(::HomeViewModel)
    viewModelOf(::SearchViewModel)
    viewModelOf(::FavoritesViewModel)
    viewModelOf(::HomeLayoutViewModel)
    viewModelOf(::AddHomeRowViewModel)
    viewModelOf(::ItemMenuViewModel)
    viewModelOf(::LibraryTabViewModel)
    singleOf(::LibrarySorts)
    viewModel { params -> BrowseViewModel(params.get(), get(), get(), get()) }
    viewModel { params -> DetailViewModel(params.get(), params.get(), params.get(), get(), get(), get(), get()) }
    viewModel { params -> PlaylistViewModel(params.get(), params.get(), get()) }
    viewModel { params -> CollectionViewModel(params.get(), params.get(), get()) }
    viewModel { params -> TitleListViewModel(params.get(), get(), get(), get()) }
    viewModel { params -> PersonViewModel(params.get(), params.get(), get()) }
}
