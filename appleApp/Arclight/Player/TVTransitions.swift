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

private enum Screen { case tuningIn, on, line, dot, off }

private struct TVTransitions: ViewModifier {
    let onClosed: @MainActor () -> Void
    @State private var screen = Screen.tuningIn
    @Environment(\.accessibilityReduceMotion) private var reducesMotion
    @Environment(\.theme) private var theme

    private static var lineHeight: CGFloat { 0.006 }

    func body(content: Content) -> some View {
        content
            .scaleEffect(x: screen == .dot || screen == .off ? 0.004 : 1, y: screen == .on || screen == .tuningIn ? 1 : Self.lineHeight)
            .brightness(screen == .line || screen == .dot ? 0.6 : 0)
            .opacity(screen == .off ? 0 : 1)
            .overlay { if screen == .line || screen == .dot { glow } }
            .overlay { if screen == .tuningIn { TuneInCurtain { screen = .on } } }
            .background(.black)
            .environment(\.closePlayer, ClosePlayerAction(close: switchOff))
            .onAppear { if reducesMotion { screen = .on } }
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

private struct TuneInCurtain: View {
    let onDone: () -> Void
    @State private var strength = 1.0
    @State private var isShowing = true
    @State private var size = CGSize.zero

    var body: some View {
        ZStack {
            Color.black
            StaticTexture(density: 0.8, alpha: 0.85, seed: 41)
            ArclightMark(height: 44)
        }
        .glitchTear(strength > 0.4 ? 0 : strength * 2, seed: 41)
        .opacity(isShowing ? 1 : 0)
        .ignoresSafeArea()
        .allowsHitTesting(false)
        .onGeometryChange(for: CGSize.self, of: \.size) { size = $0 }
        .task(id: size) {
            try? await Task.sleep(for: .milliseconds(150))
            guard !Task.isCancelled else { return }
            withAnimation(.linear(duration: 0.25)) { strength = 0; isShowing = false } completion: { onDone() }
        }
    }
}
