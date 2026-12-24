package studio.gooofy.arclight.umbrella

import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.core.parameter.parametersOf
import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import platform.Foundation.languageCode
import platform.UIKit.UIDevice
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.storage.KeychainSecureStore
import studio.gooofy.arclight.core.storage.UserDefaultsStore
import studio.gooofy.arclight.features.account.data.AccountServer
import studio.gooofy.arclight.features.account.domain.SyncEngine
import studio.gooofy.arclight.features.account.presentation.AccountViewModel
import studio.gooofy.arclight.features.account.presentation.WelcomeViewModel
import studio.gooofy.arclight.features.cast.data.CastReceiverHost
import studio.gooofy.arclight.features.cast.data.IosNearbyNetwork
import studio.gooofy.arclight.features.cast.presentation.CastDevicesViewModel
import studio.gooofy.arclight.features.cast.presentation.CastSignInViewModel
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.domain.HomeReadiness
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
import studio.gooofy.arclight.features.library.presentation.UnifiedLibraryViewModel
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.presentation.Diagnostics
import studio.gooofy.arclight.features.playback.presentation.MediaInfoViewModel
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.PlayerViewModel
import studio.gooofy.arclight.features.pro.domain.StoreBilling
import studio.gooofy.arclight.features.pro.presentation.PaywallViewModel
import studio.gooofy.arclight.features.pro.presentation.ProViewModel
import studio.gooofy.arclight.features.profiles.presentation.EditProfileViewModel
import studio.gooofy.arclight.features.profiles.presentation.PinViewModel
import studio.gooofy.arclight.features.profiles.presentation.ProfilesViewModel
import studio.gooofy.arclight.features.settings.domain.AppearanceRepository
import studio.gooofy.arclight.features.settings.domain.CrashReportConsent
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.features.sources.presentation.AddServerViewModel
import studio.gooofy.arclight.features.sources.presentation.ServerSettingsViewModel
import studio.gooofy.arclight.features.trakt.domain.TraktEngine
import studio.gooofy.arclight.features.trakt.presentation.TraktViewModel

@OptIn(ExperimentalNativeApi::class)
object ArclightShared {
    private lateinit var koin: Koin

    fun start(appVersion: String, billing: StoreBilling?, accountServer: AccountServer?, traktClientId: String) {
        val client = ClientInfo("Arclight", appVersion, UIDevice.currentDevice.name, NSLocale.currentLocale.languageCode, Platform.isDebugBinary)
        koin = startKoin { modules(arclightModules(client, ::KeychainSecureStore, ::UserDefaultsStore, billing, accountServer, ::IosNearbyNetwork, traktClientId)) }.koin
        koin.get<SyncEngine>().start()
        koin.get<TraktEngine>().start()
    }

    fun crashReportConsent() = CrashReportConsent(UserDefaultsStore())

    fun diagnostics(): Diagnostics = koin.get()

    fun appResumed() = koin.get<AppResume>().resumed()

    fun appPaused() = koin.get<AppResume>().paused()

    fun castReceiver(): CastReceiverHost = koin.get()

    fun castDevicesViewModel(): CastDevicesViewModel = koin.get()

    fun castSignInViewModel(): CastSignInViewModel = koin.get()

    fun addServerViewModel(): AddServerViewModel = koin.get()
    fun serverSettingsViewModel(sourceId: String): ServerSettingsViewModel = koin.get { parametersOf(sourceId) }

    fun homeViewModel(): HomeViewModel = koin.get()

    fun unifiedLibraryViewModel(): UnifiedLibraryViewModel = koin.get()

    fun searchViewModel(): SearchViewModel = koin.get()
    fun favoritesViewModel(): FavoritesViewModel = koin.get()

    fun homeLayoutViewModel(): HomeLayoutViewModel = koin.get()

    fun addHomeRowViewModel(): AddHomeRowViewModel = koin.get()

    fun appearanceViewModel(): AppearanceViewModel = koin.get()

    fun showsSplash(): Boolean = koin.get<AppearanceRepository>().settings.value.showsSplash

    fun claimSplashSound(): Boolean = koin.get<AppearanceRepository>().claimSplashSound()

    fun homeReadiness(): HomeReadiness = koin.get()

    fun profilesViewModel(): ProfilesViewModel = koin.get()

    fun pinViewModel(profileId: String): PinViewModel = koin.get { parametersOf(profileId) }

    fun editProfileViewModel(profileId: String?): EditProfileViewModel = koin.get { parametersOf(profileId) }

    fun proViewModel(): ProViewModel = koin.get()

    fun accountViewModel(): AccountViewModel = koin.get()

    fun welcomeViewModel(): WelcomeViewModel = koin.get()

    fun traktViewModel(): TraktViewModel = koin.get()

    fun paywallViewModel(): PaywallViewModel = koin.get()

    fun playbackSettingsViewModel(): PlaybackSettingsViewModel = koin.get()

    fun browseViewModel(target: BrowseTarget): BrowseViewModel = koin.get { parametersOf(target) }

    fun detailViewModel(sourceId: String, itemId: String, capabilities: DeviceCapabilities): DetailViewModel =
        koin.get { parametersOf(SourceId(sourceId), ItemId(itemId), capabilities) }

    fun playlistViewModel(sourceId: String, itemId: String): PlaylistViewModel =
        koin.get { parametersOf(SourceId(sourceId), ItemId(itemId)) }

    fun collectionViewModel(sourceId: String, itemId: String): CollectionViewModel =
        koin.get { parametersOf(SourceId(sourceId), ItemId(itemId)) }

    fun titleListViewModel(listId: String): TitleListViewModel = koin.get { parametersOf(listId) }

    fun personViewModel(sourceId: String, personId: String): PersonViewModel =
        koin.get { parametersOf(SourceId(sourceId), ItemId(personId)) }

    fun itemMenuViewModel(): ItemMenuViewModel = koin.get()


    fun libraryTabViewModel(): LibraryTabViewModel = koin.get()

    fun mediaInfoViewModel(sourceId: String, itemId: String, versionId: String?, capabilities: DeviceCapabilities): MediaInfoViewModel =
        koin.get { parametersOf(SourceId(sourceId), ItemId(itemId), versionId?.let(::VersionId), capabilities) }

    fun playerViewModel(sourceId: String, itemId: String, start: PlaybackStart, capabilities: DeviceCapabilities, isOnMobileData: Boolean): PlayerViewModel =
        koin.get { parametersOf(SourceId(sourceId), ItemId(itemId), start, capabilities, isOnMobileData) }
}
