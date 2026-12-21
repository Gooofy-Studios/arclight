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
    func bulbGlow(_ color: Color, isLit: Bool) -> some View {
        background {
            Circle()
                .fill(EllipticalGradient(colors: [color.opacity(0.6), color.opacity(0)], center: .center, startRadiusFraction: 0.2, endRadiusFraction: 0.5))
                .scaleEffect(2.1)
                .opacity(isLit ? 1 : 0)
        }
    }

    func glitchFlash(_ flash: Double, warm: Color, cool: Color, glow: Color) -> some View {
        scaleEffect(1 + flash * 0.15)
            .background {
                if flash > 0 {
                    ZStack {
                        Circle().fill(warm.opacity(flash)).offset(x: -2)
                        Circle().fill(cool.opacity(flash)).offset(x: 2)
                    }
                    .shadow(color: glow.opacity(flash), radius: 8)
                }
            }
    }
}
