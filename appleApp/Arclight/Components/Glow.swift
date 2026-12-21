import SwiftUI

struct GlowingCaret: View {
    private static var blinkStep: Duration { .milliseconds(530) }

    let width: CGFloat
    let height: CGFloat
    var blinks = true
    @State private var isShown = true
    @Environment(\.theme) private var theme
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        Rectangle()
            .fill(theme.colors.accentBright)
            .frame(width: width, height: height)
            .shadow(color: theme.colors.accentBright, radius: 4)
            .opacity(isShown ? 1 : 0)
            .task { await blink() }
    }

    private func blink() async {
        guard blinks, !reducesMotion else { return }
        while !Task.isCancelled {
            try? await Task.sleep(for: Self.blinkStep)
            isShown.toggle()
        }
    }
}

extension View {
    func pressGlitch(_ isPressed: Bool) -> some View {
        modifier(PressGlitch(isPressed: isPressed))
    }

    func bulbGlow(_ color: Color, isLit: Bool) -> some View {
        background {
            Circle()
                .fill(EllipticalGradient(colors: [color.opacity(0.3), color.opacity(0)], center: .center, startRadiusFraction: 0.2, endRadiusFraction: 0.5))
                .scaleEffect(1.7)
                .opacity(isLit ? 1 : 0)
        }
    }
}

private struct PressGlitch: ViewModifier {
    private static var split: CGFloat { 3 }
    private static var jump: CGFloat { 2 }
    private static var linger: Duration { .milliseconds(150) }

    let isPressed: Bool
    @State private var isShowing = false
    @Environment(\.theme) private var theme
    @Environment(\.showsGlitches) private var showsGlitches
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    func body(content: Content) -> some View {
        let isOn = isShowing && showsGlitches && !reducesMotion
        content
            .background {
                if isOn {
                    ZStack {
                        Capsule().fill(theme.colors.glitchWarm).offset(x: -Self.split)
                        Capsule().fill(theme.colors.glitchCool).offset(x: Self.split)
                    }
                }
            }
            .offset(x: isOn ? Self.jump : 0)
            .task(id: isPressed) {
                if isPressed { return isShowing = true }
                try? await Task.sleep(for: Self.linger)
                isShowing = false
            }
    }
}
