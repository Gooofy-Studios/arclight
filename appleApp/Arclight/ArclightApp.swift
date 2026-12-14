import Shared
import SwiftUI

@main
struct ArclightApp: App {
    init() {
        ArclightShared.shared.start(appVersion: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0")
    }

    var body: some Scene {
        WindowGroup {
            WithViewModel(make: { ViewModelStore(ArclightShared.shared.appearanceViewModel(), state: \.state) }) { appearance in
                ThemedRoot(settings: appearance.state) {
                    RootView(appearance: appearance)
                }
            }
        }
    }
}
