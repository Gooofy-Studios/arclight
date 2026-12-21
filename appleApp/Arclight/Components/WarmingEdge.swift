import SwiftUI

struct WarmingEdge: View {
    private static var warmUp: Duration { .milliseconds(250) }
    private static var coolDown: Double { 0.7 }

    @State private var isLit = true
    @Environment(\.theme) private var theme
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        Rectangle()
            .fill(theme.colors.accentBright)
            .frame(height: 1.5)
            .shadow(color: theme.colors.accentBright, radius: 6)
            .opacity(isLit && !reducesMotion ? 1 : 0)
            .allowsHitTesting(false)
            .task {
                try? await Task.sleep(for: Self.warmUp)
                withAnimation(.easeOut(duration: Self.coolDown)) { isLit = false }
            }
    }
}
