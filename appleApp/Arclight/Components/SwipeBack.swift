import SwiftUI
import UIKit

@MainActor
enum SwipeBack {
    static var isEnabled = true
}

extension UINavigationController: @retroactive UIGestureRecognizerDelegate {
    override open func viewDidLoad() {
        super.viewDidLoad()
        interactivePopGestureRecognizer?.delegate = self
    }

    public func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool {
        SwipeBack.isEnabled && viewControllers.count > 1
    }
}

extension View {
    func disablesSwipeBack() -> some View {
        onAppear { SwipeBack.isEnabled = false }
            .onDisappear { SwipeBack.isEnabled = true }
    }
}
