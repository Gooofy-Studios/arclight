import Shared
import SwiftUI

@main
struct ArclightApp: App {
    init() {
        ArclightShared.shared.start(
            appVersion: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0",
            billing: RevenueCatBilling.make(),
            accountServer: AccountServer.companion.of(
                project: Bundle.main.object(forInfoDictionaryKey: "SupabaseProject") as? String ?? "",
                key: Bundle.main.object(forInfoDictionaryKey: "SupabaseKey") as? String ?? ""
            )
        )
    }

    var body: some Scene {
        WindowGroup {
            WithViewModel(make: { ViewModelStore(ArclightShared.shared.appearanceViewModel(), state: \.state) }) { appearance in
                WithViewModel(make: { ViewModelStore(ArclightShared.shared.proViewModel(), state: \.state) }) { pro in
                    ThemedRoot(settings: appearance.state) {
                        RootView(appearance: appearance, pro: pro)
                    }
                }
            }
        }
    }
}
