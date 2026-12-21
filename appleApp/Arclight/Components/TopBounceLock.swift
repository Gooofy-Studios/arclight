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
    private static var pixelSlack: CGFloat { 0.5 }

    private var observation: NSKeyValueObservation?
    private var isClamping = false

    override func didMoveToWindow() {
        super.didMoveToWindow()
        guard observation == nil, let scrollView = enclosingScrollView else { return }
        observation = scrollView.observe(\.contentOffset) { [weak self] scrollView, _ in
            MainActor.assumeIsolated { self?.clampTop(of: scrollView) }
        }
    }

    private var enclosingScrollView: UIScrollView? {
        sequence(first: superview, next: { $0?.superview }).lazy.compactMap { $0 as? UIScrollView }.first
    }

    private func clampTop(of scrollView: UIScrollView) {
        let top = -scrollView.adjustedContentInset.top
        guard !isClamping, scrollView.contentOffset.y < top - Self.pixelSlack else { return }
        isClamping = true
        scrollView.contentOffset.y = top
        isClamping = false
    }
}
