import SwiftUI
import UIKit

extension View {
    func locksTopBounce() -> some View {
        background(TopBounceLock())
    }
}

private struct TopBounceLock: UIViewRepresentable {
    func makeUIView(context: Context) -> LockView { LockView() }
    func updateUIView(_ uiView: LockView, context: Context) {}
}

private final class LockView: UIView {
    private var observation: NSKeyValueObservation?

    override func didMoveToWindow() {
        super.didMoveToWindow()
        guard observation == nil, let scrollView = enclosingScrollView else { return }
        observation = scrollView.observe(\.contentOffset) { scrollView, _ in
            MainActor.assumeIsolated { Self.clampTop(of: scrollView) }
        }
    }

    private var enclosingScrollView: UIScrollView? {
        sequence(first: superview, next: { $0?.superview }).lazy.compactMap { $0 as? UIScrollView }.first
    }

    private static func clampTop(of scrollView: UIScrollView) {
        let top = -scrollView.adjustedContentInset.top
        if scrollView.contentOffset.y < top {
            scrollView.contentOffset.y = top
        }
    }
}
