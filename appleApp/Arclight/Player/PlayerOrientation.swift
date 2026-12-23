import SwiftUI
import UIKit

@MainActor
enum PlayerOrientation {
    private(set) static var supported = appDefault

    static var appDefault: UIInterfaceOrientationMask {
        UIDevice.current.userInterfaceIdiom == .pad ? .all : .portrait
    }

    private(set) static var locksScene = false
    private static var turn: Task<Void, Never>?

    static func lock(_ orientations: UIInterfaceOrientationMask, turningTo target: UIInterfaceOrientationMask? = nil) {
        guard let scene = currentScene else { return supported = orientations }
        rotate(to: target ?? orientations, in: scene) { hasRotated in
            let staysPut = hasRotated && UIDevice.current.userInterfaceIdiom == .pad
            support(staysPut ? current.mask : orientations, in: scene)
            setSceneLocked(staysPut, in: scene)
        }
    }

    static func unlock() {
        guard let scene = currentScene else { return supported = appDefault }
        rotate(to: appDefault, in: scene)
    }

    private static func rotate(to target: UIInterfaceOrientationMask, in scene: UIWindowScene, onEnd: @escaping @MainActor (Bool) -> Void = { _ in }) {
        turn?.cancel()
        let wasLocked = isLockedBySystem(scene)
        setSceneLocked(false, in: scene)
        if !wasLocked { request(target, in: scene) }
        turn = Task {
            if wasLocked {
                await wait { !isLockedBySystem(scene) }
                guard !Task.isCancelled else { return }
                request(target, in: scene)
            }
            let hasRotated = await wait { !target.isDisjoint(with: scene.effectiveGeometry.interfaceOrientation.mask) }
            guard !Task.isCancelled else { return }
            onEnd(hasRotated)
        }
    }

    private static func request(_ orientations: UIInterfaceOrientationMask, in scene: UIWindowScene) {
        support(orientations, in: scene)
        scene.requestGeometryUpdate(.iOS(interfaceOrientations: orientations))
    }

    private static func support(_ orientations: UIInterfaceOrientationMask, in scene: UIWindowScene) {
        supported = orientations
        presentedChain(in: scene).forEach { $0.setNeedsUpdateOfSupportedInterfaceOrientations() }
    }

    @discardableResult
    private static func wait(until isDone: () -> Bool) async -> Bool {
        for _ in 0..<20 where !Task.isCancelled {
            if isDone() { return true }
            try? await Task.sleep(for: .milliseconds(50))
        }
        return isDone()
    }

    private static func isLockedBySystem(_ scene: UIWindowScene) -> Bool {
        guard #available(iOS 26.0, *) else { return false }
        return scene.effectiveGeometry.isInterfaceOrientationLocked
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

    static var current: UIInterfaceOrientation {
        currentScene?.effectiveGeometry.interfaceOrientation ?? .unknown
    }

    static var portrait: UIInterfaceOrientationMask {
        UIDevice.current.userInterfaceIdiom == .pad ? [.portrait, .portraitUpsideDown] : .portrait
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
