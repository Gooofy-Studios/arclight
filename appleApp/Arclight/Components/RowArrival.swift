import SwiftUI

extension View {
    func rowArrival(_ index: Int) -> some View {
        modifier(RowArrival(index: index))
    }
}

private struct ArrivalFrame {
    var lift: CGFloat = 0
    var opacity: Double = 1
}

private struct RowArrival: ViewModifier {
    private static var stagger: Double { 0.07 }
    private static var drop: CGFloat { 24 }

    let index: Int
    @State private var hasArrived = false
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    func body(content: Content) -> some View {
        content
            .keyframeAnimator(initialValue: ArrivalFrame(), trigger: hasArrived) { view, frame in
                view.offset(y: frame.lift).opacity(frame.opacity)
            } keyframes: { _ in
                let wait = Double(index + 1) * Self.stagger
                KeyframeTrack(\.lift) {
                    LinearKeyframe(Self.drop, duration: wait)
                    SpringKeyframe(0, duration: 0.4, spring: .snappy)
                }
                KeyframeTrack(\.opacity) {
                    LinearKeyframe(0, duration: wait)
                    LinearKeyframe(0.9, duration: 0.16)
                    LinearKeyframe(0.3, duration: 0.017)
                    LinearKeyframe(1, duration: 0.14)
                }
            }
            .onAppear { if !reducesMotion { hasArrived = true } }
    }
}
