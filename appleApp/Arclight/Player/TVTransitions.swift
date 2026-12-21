import SwiftUI

struct ClosePlayerAction {
    let close: @MainActor () -> Void

    @MainActor func callAsFunction() { close() }
}

extension EnvironmentValues {
    @Entry var closePlayer = ClosePlayerAction {}
}

extension View {
    func tvTransitions(onClosed: @escaping @MainActor () -> Void) -> some View {
        modifier(TVTransitions(onClosed: onClosed))
    }
}

private enum Screen { case on, line, dot, off }

private struct TVTransitions: ViewModifier {
    let onClosed: @MainActor () -> Void
    @State private var screen = Screen.on
    @Environment(\.accessibilityReduceMotion) private var reducesMotion
    @Environment(\.theme) private var theme

    private static var lineHeight: CGFloat { 0.006 }

    func body(content: Content) -> some View {
        content
            .scaleEffect(x: screen == .dot || screen == .off ? 0.004 : 1, y: screen == .on ? 1 : Self.lineHeight)
            .brightness(screen == .line || screen == .dot ? 0.6 : 0)
            .opacity(screen == .off ? 0 : 1)
            .overlay { if screen == .line || screen == .dot { glow } }
            .background(.black)
            .environment(\.closePlayer, ClosePlayerAction(close: switchOff))
    }

    private var glow: some View {
        Ellipse()
            .fill(RadialGradient(colors: [theme.colors.accentBright.opacity(0.9), .clear], center: .center, startRadius: 0, endRadius: 220))
            .frame(width: screen == .dot ? 24 : nil, height: 40)
            .blur(radius: 6)
            .allowsHitTesting(false)
    }

    private func switchOff() {
        guard !reducesMotion, screen != .line else { return onClosed() }
        withAnimation(.easeIn(duration: 0.12)) { screen = .line } completion: {
            withAnimation(.easeOut(duration: 0.1)) { screen = .dot } completion: {
                withAnimation(.easeOut(duration: 0.06)) { screen = .off } completion: { onClosed() }
            }
        }
    }
}
