import SwiftUI

extension View {
    func rowArrival(_ index: Int, glitches: Bool) -> some View {
        modifier(RowArrival(index: index, glitches: glitches))
    }
}

private struct ArrivalFrame {
    var lift: CGFloat = 0
    var opacity: Double = 1
}

private struct RowArrival: ViewModifier {
    private static var stagger: Double { 0.07 }
    private static var drop: CGFloat { 24 }
    private static var fadeIn: Double { 0.3 }
    private static var tearDelay: Double { 0.12 }

    let index: Int
    let glitches: Bool
    @State private var hasArrived = false
    @State private var hasTorn = false
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    private var wait: Double { Double(index + 1) * Self.stagger }

    func body(content: Content) -> some View {
        content
            .keyframeAnimator(initialValue: ArrivalFrame(), trigger: hasArrived) { view, frame in
                view.offset(y: frame.lift).opacity(frame.opacity)
            } keyframes: { _ in
                KeyframeTrack(\.lift) {
                    LinearKeyframe(Self.drop, duration: wait)
                    SpringKeyframe(0, duration: 0.4, spring: .snappy)
                }
                KeyframeTrack(\.opacity) {
                    LinearKeyframe(0, duration: wait)
                    LinearKeyframe(1, duration: Self.fadeIn)
                }
            }
            .contentTear(on: hasTorn)
            .task { await arrive() }
    }

    private func arrive() async {
        guard !reducesMotion, !hasArrived else { return }
        hasArrived = true
        guard glitches else { return }
        try? await Task.sleep(for: .seconds(wait + Self.tearDelay))
        hasTorn = true
    }
}
