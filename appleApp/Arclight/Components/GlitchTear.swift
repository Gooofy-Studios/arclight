import SwiftUI

struct GlitchPulse {
    static let arrival: Duration = .milliseconds(250)

    var strength: Double = 0
    var sweep: Double = 1

    var isRunning: Bool { sweep < 1 }
}

extension View {
    func glitchArrival<Key: Equatable>(on key: Key, isEnabled: Bool = true, duration: Duration = GlitchPulse.arrival) -> some View {
        modifier(GlitchArrival(key: key, isEnabled: isEnabled, duration: duration))
    }

    func glitchTear(_ strength: Double, seed: Int) -> some View {
        modifier(GlitchTear(strength: strength, seed: seed))
    }
}

private struct GlitchArrival<Key: Equatable>: ViewModifier {
    let key: Key
    let isEnabled: Bool
    let duration: Duration
    @State private var start: Date?
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    private static var sweepShare: CGFloat { 0.14 }

    func body(content: Content) -> some View {
        TimelineView(.animation(paused: start == nil)) { timeline in
            let pulse = pulse(at: timeline.date)
            content
                .glitchTear(pulse.strength, seed: seed)
                .overlay { if pulse.isRunning { sweepBand(pulse.sweep) } }
        }
        .onChange(of: key) {
            guard isEnabled, !reducesMotion else { return }
            start = .now
            Task {
                try? await Task.sleep(for: duration)
                start = nil
            }
        }
    }

    private var seed: Int { abs(String(describing: key).hashValue % 997) }

    private func sweepBand(_ progress: Double) -> some View {
        GeometryReader { proxy in
            let height = proxy.size.height * Self.sweepShare
            StaticTexture(density: 0.75, alpha: 0.9, seed: UInt32(seed))
                .frame(height: height)
                .offset(y: (proxy.size.height + height) * progress - height)
        }
        .allowsHitTesting(false)
    }

    private func pulse(at date: Date) -> GlitchPulse {
        guard let start else { return GlitchPulse() }
        let length = Double(duration.components.attoseconds) / 1e18 + Double(duration.components.seconds)
        let progress = min(1, date.timeIntervalSince(start) / length)
        return GlitchPulse(strength: Self.strength(at: progress), sweep: progress)
    }

    private static func strength(at progress: Double) -> Double {
        let keys: [(Double, Double)] = [(0, 0), (1.0 / 6, 1), (0.5, 0.3), (2.0 / 3, 0.8), (1, 0)]
        for (index, key) in keys.enumerated().dropFirst() where progress <= key.0 {
            let previous = keys[index - 1]
            return previous.1 + (key.1 - previous.1) * (progress - previous.0) / (key.0 - previous.0)
        }
        return 0
    }
}

private struct GlitchTear: ViewModifier {
    let strength: Double
    let seed: Int
    @Environment(\.theme) private var theme

    private static var maxShiftShare: CGFloat { 0.06 }
    private static var edgeWidth: CGFloat { 2 }

    func body(content: Content) -> some View {
        content
            .offset(x: strength * 6 * (seed.isMultiple(of: 2) ? 1 : -1))
            .overlay {
                if strength > 0 {
                    Canvas { context, size in drawBands(in: &context, size: size) }
                        .allowsHitTesting(false)
                }
            }
    }

    private func drawBands(in context: inout GraphicsContext, size: CGSize) {
        for band in TearBand.bands(seed: seed) {
            let top = band.top * size.height
            let height = band.height * size.height
            let shift = band.shift * strength * size.width * Self.maxShiftShare
            let slice = CGRect(x: max(0, shift), y: top, width: size.width - abs(shift), height: height)
            context.fill(Path(slice), with: .color(theme.colors.bg.opacity(0.55 * strength)))
            drawDashes(in: &context, slice: slice, seed: band.seed)
            let leading = shift > 0 ? shift - Self.edgeWidth : size.width + shift
            context.fill(Path(CGRect(x: leading, y: top, width: Self.edgeWidth, height: height)), with: .color(theme.colors.glitchWarm.opacity(0.85 * strength)))
            context.fill(Path(CGRect(x: 0, y: top + height - Self.edgeWidth, width: size.width * strength, height: Self.edgeWidth)), with: .color(theme.colors.glitchCool.opacity(0.85 * strength)))
        }
    }

    private func drawDashes(in context: inout GraphicsContext, slice: CGRect, seed: UInt64) {
        var random = SplitMix(state: seed)
        var y = slice.minY
        while y < slice.maxY {
            var x = slice.minX - random.unit() * 8
            while x < slice.maxX {
                let length = 2 + random.unit() * 9
                if random.unit() < 0.6 {
                    let color = random.unit() > 0.6 ? theme.colors.accentBright : theme.colors.accent
                    context.fill(Path(CGRect(x: x, y: y, width: length, height: 1.6)), with: .color(color.opacity(strength * 0.8)))
                }
                x += length + random.unit() * 5
            }
            y += 2.6
        }
    }
}

private struct TearBand {
    let top: CGFloat
    let height: CGFloat
    let shift: CGFloat
    let seed: UInt64

    static func bands(seed: Int) -> [TearBand] {
        var random = SplitMix(state: UInt64(seed) &+ 1)
        return (0..<5).map { _ in
            TearBand(
                top: random.unit(),
                height: 0.03 + random.unit() * 0.04,
                shift: (random.unit() > 0.5 ? 1 : -1) * (0.4 + random.unit() * 0.6),
                seed: random.next()
            )
        }
    }
}

private struct SplitMix {
    var state: UInt64

    mutating func next() -> UInt64 {
        state &+= 0x9E37_79B9_7F4A_7C15
        var z = state
        z = (z ^ (z >> 30)) &* 0xBF58_476D_1CE4_E5B9
        z = (z ^ (z >> 27)) &* 0x94D0_49BB_1331_11EB
        return z ^ (z >> 31)
    }

    mutating func unit() -> CGFloat { CGFloat(next() >> 11) / CGFloat(1 << 53) }
}
