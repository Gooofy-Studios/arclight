import SwiftUI
import UIKit

@MainActor
enum PlayerOrientation {
    private(set) static var supported = appDefault

    static var appDefault: UIInterfaceOrientationMask {
        UIDevice.current.userInterfaceIdiom == .pad ? .all : .portrait
    }

    static func lock(_ orientations: UIInterfaceOrientationMask) {
        supported = orientations
        guard let scene = currentScene else { return }
        scene.keyWindow?.rootViewController?.setNeedsUpdateOfSupportedInterfaceOrientations()
        scene.requestGeometryUpdate(.iOS(interfaceOrientations: orientations))
    }

    static func unlock() {
        lock(appDefault)
    }

    private static var currentScene: UIWindowScene? {
        UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
    }
}

extension DismissAction {
    @MainActor func rotatingBack() {
        var transaction = Transaction()
        transaction.disablesAnimations = true
        withTransaction(transaction) {
            PlayerOrientation.unlock()
            callAsFunction()
        }
    }
}

final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, supportedInterfaceOrientationsFor window: UIWindow?) -> UIInterfaceOrientationMask {
        MainActor.assumeIsolated { PlayerOrientation.supported }
    }
}
