import SwiftUI

struct CollapsingWordmark: View {
    private static var boltShare: CGFloat { 0.25 }

    let isCollapsed: Bool
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        Wordmark()
            .mask(alignment: .leading) {
                GeometryReader { proxy in
                    Rectangle().frame(width: proxy.size.width * (isCollapsed ? Self.boltShare : 1))
                }
            }
            .animation(reducesMotion ? nil : .easeInOut(duration: 0.25), value: isCollapsed)
            .glitchArrival(on: isCollapsed)
    }
}
