import Shared
import SwiftUI

@main
struct ArclightApp: App {
    init() {
        ArclightShared.shared.start(appVersion: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0")
    }

    var body: some Scene {
        WindowGroup {
            HomeView()
        }
    }
}
