import SwiftUI
import UIKit

@MainActor
enum PlayerOrientation {
    private(set) static var supported = appDefault

    static var appDefault: UIInterfaceOrientationMask {
        UIDevice.current.userInterfaceIdiom == .pad ? .all : .portrait
    }

    static var followsDevice: UIInterfaceOrientationMask {
        UIDevice.current.userInterfaceIdiom == .pad ? .all : .allButUpsideDown
    }

    private(set) static var locksScene = false
    private static var relock: Task<Void, Never>?

    static func lock(_ orientations: UIInterfaceOrientationMask) {
        supported = orientations
        guard let scene = currentScene else { return }
        setSceneLocked(false, in: scene)
        presentedChain(in: scene).forEach { $0.setNeedsUpdateOfSupportedInterfaceOrientations() }
        scene.requestGeometryUpdate(.iOS(interfaceOrientations: orientations))
        relockOnceRotated(to: orientations, in: scene)
    }

    private static func relockOnceRotated(to orientations: UIInterfaceOrientationMask, in scene: UIWindowScene) {
        relock?.cancel()
        guard UIDevice.current.userInterfaceIdiom == .pad, orientations != followsDevice else { return }
        relock = Task {
            for _ in 0..<20 where !Task.isCancelled {
                let current = scene.effectiveGeometry.interfaceOrientation.mask
                if !current.isEmpty, orientations.contains(current) {
                    setSceneLocked(true, in: scene)
                    return
                }
                try? await Task.sleep(for: .milliseconds(50))
            }
        }
    }

    private static func setSceneLocked(_ locked: Bool, in scene: UIWindowScene) {
        guard #available(iOS 26.0, *), locksScene != locked else { return }
        installSceneLockPreference
        locksScene = locked
        presentedChain(in: scene).forEach { $0.setNeedsUpdateOfPrefersInterfaceOrientationLocked() }
    }

    private static let installSceneLockPreference: Void = {
        guard let system = class_getInstanceMethod(UIViewController.self, NSSelectorFromString("prefersInterfaceOrientationLocked")),
              let ours = class_getInstanceMethod(UIViewController.self, #selector(getter: UIViewController.arclightPrefersOrientationLocked))
        else { return }
        method_exchangeImplementations(system, ours)
    }()

    static func unlock() {
        lock(appDefault)
    }

    static var current: UIInterfaceOrientation {
        currentScene?.effectiveGeometry.interfaceOrientation ?? .unknown
    }

    static func blocks(_ orientation: UIInterfaceOrientation) -> Bool {
        orientation != current && (locksScene || !supported.contains(orientation.mask))
    }

    static var held: UIInterfaceOrientation? {
        let held = UIDevice.current.orientation.interfaceOrientation
        return followsDevice.contains(held.mask) && !held.mask.isEmpty ? held : nil
    }

    private static func presentedChain(in scene: UIWindowScene) -> [UIViewController] {
        Array(sequence(first: scene.keyWindow?.rootViewController) { $0?.presentedViewController }.compactMap { $0 })
    }

    private static var currentScene: UIWindowScene? {
        UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
    }
}

private extension UIViewController {
    @objc var arclightPrefersOrientationLocked: Bool {
        MainActor.assumeIsolated { PlayerOrientation.locksScene }
    }
}

private extension UIDeviceOrientation {
    var interfaceOrientation: UIInterfaceOrientation {
        switch self {
        case .portrait: .portrait
        case .portraitUpsideDown: .portraitUpsideDown
        case .landscapeLeft: .landscapeRight
        case .landscapeRight: .landscapeLeft
        default: .unknown
        }
    }
}

extension UIInterfaceOrientation {
    var mask: UIInterfaceOrientationMask {
        switch self {
        case .portrait: .portrait
        case .portraitUpsideDown: .portraitUpsideDown
        case .landscapeLeft: .landscapeLeft
        case .landscapeRight: .landscapeRight
        default: []
        }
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
