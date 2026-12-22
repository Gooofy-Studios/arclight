import Shared
import SwiftUI

@main
struct ArclightApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @Environment(\.scenePhase) private var scenePhase

    init() {
        CrashReports.start()
        MobileData.startWatching()
        ArclightShared.shared.start(
            appVersion: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0",
            billing: RevenueCatBilling.make(),
            accountServer: AccountServer.companion.of(
                project: Bundle.main.object(forInfoDictionaryKey: "SupabaseProject") as? String ?? "",
                key: Bundle.main.object(forInfoDictionaryKey: "SupabaseKey") as? String ?? ""
            ),
            traktClientId: Bundle.main.object(forInfoDictionaryKey: "TraktClientID") as? String ?? ""
        )
    }

    var body: some Scene {
        WindowGroup {
            WithViewModel(make: { ViewModelStore(ArclightShared.shared.appearanceViewModel(), state: \.state) }) { appearance in
                WithViewModel(make: { ViewModelStore(ArclightShared.shared.proViewModel(), state: \.state) }) { pro in
                    WithViewModel(make: { ViewModelStore(ArclightShared.shared.profilesViewModel(), state: \.state) }) { profiles in
                        WithViewModel(make: { ViewModelStore(ArclightShared.shared.itemMenuViewModel(), state: \.state) }) { itemMenu in
                            ThemedRoot(settings: appearance.state) {
                                RootView(appearance: appearance, pro: pro, profiles: profiles, itemMenu: itemMenu)
                            }
                            .measuresWindowLayout()
                        }
                    }
                }
            }
            .overlay { SplashOverlay() }
        }
        .onChange(of: scenePhase) { _, phase in
            switch phase {
            case .active: ArclightShared.shared.appResumed()
            case .background: ArclightShared.shared.appPaused()
            default: break
            }
        }
    }
}
