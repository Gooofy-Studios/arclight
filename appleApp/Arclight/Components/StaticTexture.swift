import SwiftUI

enum StaticFade { case none, down }

struct StaticFalloff {
    let centerX: CGFloat
    let centerY: CGFloat
    let radiusX: CGFloat
    let radiusY: CGFloat
}

struct StaticTexture: View {
    let density: Double
    let alpha: Double
    var seed: UInt32 = 7
    var falloff: StaticFalloff?
    var fade = StaticFade.none
    @Environment(\.theme) private var theme

    private static let rowPitch: CGFloat = 2.6
    private static let dashHeight: CGFloat = 1.6
    private static let minDash: CGFloat = 2
    private static let dashSpread: CGFloat = 9
    private static let gapSpread: CGFloat = 5
    private static let startJitter: CGFloat = 8
    private static let minDashAlpha = 0.15

    var body: some View {
        Canvas { context, size in
            drawDashes(in: &context, size: size)
        }
        .drawingGroup()
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    private func drawDashes(in context: inout GraphicsContext, size: CGSize) {
        var random = SeededRandom(seed: seed)
        let rows = Int(size.height / Self.rowPitch)
        for row in 0..<rows {
            let y = CGFloat(row) * Self.rowPitch
            var x = -random.next() * Self.startJitter
            while x < size.width {
                let length = Self.minDash + random.next() * Self.dashSpread
                let weight = falloff?.weight(x: x / size.width, y: y / size.height) ?? 1
                let presence = random.next()
                let inkRoll = random.next()
                let alphaRoll = random.next()
                if presence < density {
                    let color = ink(inkRoll)
                    let dashAlpha = (Self.minDashAlpha + Double(alphaRoll) * (1 - Self.minDashAlpha)) * weight * alpha * fadeAt(y: y, height: size.height)
                    context.fill(Path(CGRect(x: x, y: y, width: length, height: Self.dashHeight)), with: .color(color.opacity(min(max(dashAlpha, 0), 1))))
                }
                x += length + random.next() * Self.gapSpread
            }
        }
    }

    private func ink(_ roll: CGFloat) -> Color {
        if roll > 0.82 { return theme.colors.accentBright }
        if roll > 0.5 { return theme.colors.accent }
        return theme.colors.muted
    }

    private func fadeAt(y: CGFloat, height: CGFloat) -> Double {
        switch fade {
        case .none: 1
        case .down: fadeAlong(y, length: height, startShare: 0.3)
        }
    }

    private func fadeAlong(_ position: CGFloat, length: CGFloat, startShare: CGFloat) -> Double {
        let start = length * startShare
        return position < start ? 1 : Double(max(0, 1 - (position - start) / (length - start)))
    }
}

private extension StaticFalloff {
    func weight(x: CGFloat, y: CGFloat) -> Double {
        let dx = (x - centerX) / radiusX
        let dy = (y - centerY) / radiusY
        let reach = max(0, 1 - (dx * dx + dy * dy).squareRoot())
        return Double(reach * reach * 0.85 + 0.06)
    }
}

private struct SeededRandom {
    private var state: UInt32

    init(seed: UInt32) { state = seed }

    mutating func next() -> CGFloat {
        state = state &* 1_664_525 &+ 1_013_904_223
        return CGFloat(state) / 4_294_967_296
    }
}
