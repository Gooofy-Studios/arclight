import SwiftUI

struct GlitchPulse {
    static let arrival: Duration = .milliseconds(250)

    var strength: Double = 0
    var sweep: Double = 1

    var isRunning: Bool { sweep < 1 }

    init() {}

    init(start: Date?, duration: Duration, at date: Date) {
        guard let start else { return }
        let length = Double(duration.components.attoseconds) / 1e18 + Double(duration.components.seconds)
        sweep = min(1, date.timeIntervalSince(start) / length)
        strength = Self.strength(at: sweep)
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

extension View {
    func glitchArrival<Key: Equatable>(on key: Key, isEnabled: Bool = true, duration: Duration = GlitchPulse.arrival) -> some View {
        modifier(GlitchArrival(key: key, isEnabled: isEnabled, duration: duration))
    }

    func staticArrival<Key: Equatable>(on key: Key) -> some View {
        modifier(StaticArrival(key: key))
    }

    func glitchTear(_ strength: Double, seed: Int) -> some View {
        modifier(GlitchTear(strength: strength, seed: seed))
    }
}

private struct GlitchArrival<Key: Equatable>: ViewModifier {
    let key: Key
    let isEnabled: Bool
    let duration: Duration
    @State private var frame: CGRect = .zero
    @State private var snapshot: UIImage?

    func body(content: Content) -> some View {
        content
            .overlay { if let snapshot { PageTear(snapshot: snapshot, seed: tearSeed(key)) } }
            .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { frame = $0 }
            .modifier(PulseOnChange(key: key, isEnabled: isEnabled, duration: duration, onStart: captureSnapshot))
    }

    private func captureSnapshot() {
        snapshot = WindowSnapshot.image(of: frame)
    }
}

private struct StaticArrival<Key: Equatable>: ViewModifier {
    let key: Key

    func body(content: Content) -> some View {
        content
            .modifier(PulsedTear(seed: tearSeed(key)))
            .overlay { StaticSweep(seed: tearSeed(key)) }
            .modifier(PulseOnChange(key: key, isEnabled: true, duration: GlitchPulse.arrival))
    }
}

private struct PulsedTear: ViewModifier {
    let seed: Int
    @Environment(\.glitchPulse) private var pulse

    func body(content: Content) -> some View {
        content.glitchTear(pulse.strength, seed: seed)
    }
}

private struct StaticSweep: View {
    private static var share: CGFloat { 0.14 }

    let seed: Int
    @Environment(\.glitchPulse) private var pulse

    var body: some View {
        if pulse.isRunning { band(pulse.sweep) }
    }

    private func band(_ progress: Double) -> some View {
        GeometryReader { proxy in
            let height = proxy.size.height * Self.share
            StaticTexture(density: 0.75, alpha: 0.9, seed: UInt32(seed))
                .frame(height: height)
                .offset(y: (proxy.size.height + height) * progress - height)
        }
        .allowsHitTesting(false)
    }
}

extension EnvironmentValues {
    @Entry fileprivate var glitchPulse = GlitchPulse()
}

private struct PulseOnChange<Key: Equatable>: ViewModifier {
    let key: Key
    let isEnabled: Bool
    let duration: Duration
    var onStart: () -> Void = {}
    @State private var start: Date?
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    func body(content: Content) -> some View {
        TimelineView(.animation(paused: start == nil)) { timeline in
            content.environment(\.glitchPulse, GlitchPulse(start: start, duration: duration, at: timeline.date))
        }
        .onChange(of: key) {
            guard isEnabled, !reducesMotion else { return }
            onStart()
            start = .now
            Task {
                try? await Task.sleep(for: duration)
                start = nil
            }
        }
    }
}

private func tearSeed(_ key: some Equatable) -> Int {
    abs(String(describing: key).hashValue % 997)
}

private struct PageTear: View {
    let snapshot: UIImage
    let seed: Int
    @Environment(\.theme) private var theme
    @Environment(\.glitchPulse) private var pulse

    private var strength: Double { pulse.strength }

    private static var fringeOffset: CGFloat { 4 }
    private static var edgeWidth: CGFloat { 2 }

    var body: some View {
        if pulse.isRunning { tear }
    }

    private var tear: some View {
        Canvas { context, size in
            let image = context.resolve(Image(uiImage: snapshot))
            let page = CGRect(origin: .zero, size: size)
            for band in TearBand.pageBands(seed: seed) {
                let slice = CGRect(x: 0, y: band.top * size.height, width: size.width, height: band.height * size.height)
                let shifted = page.offsetBy(dx: band.shift * strength * size.width * TearBand.pageShiftShare, dy: 0)
                context.drawLayer { layer in
                    layer.clip(to: Path(slice))
                    layer.draw(image, in: shifted)
                    drawFringe(in: &layer, image: image, rect: shifted.offsetBy(dx: -Self.fringeOffset, dy: 0), color: theme.colors.glitchWarm)
                    drawFringe(in: &layer, image: image, rect: shifted.offsetBy(dx: Self.fringeOffset, dy: 0), color: theme.colors.glitchCool)
                }
                drawEdges(in: &context, slice: slice, shift: shifted.minX, width: size.width)
            }
        }
        .allowsHitTesting(false)
    }

    private func drawFringe(in context: inout GraphicsContext, image: GraphicsContext.ResolvedImage, rect: CGRect, color: Color) {
        context.drawLayer { fringe in
            fringe.blendMode = .screen
            fringe.opacity = 0.6 * strength
            fringe.addFilter(.colorMultiply(color))
            fringe.draw(image, in: rect)
        }
    }

    private func drawEdges(in context: inout GraphicsContext, slice: CGRect, shift: CGFloat, width: CGFloat) {
        let leading = shift > 0 ? shift - Self.edgeWidth : width + shift
        context.fill(Path(CGRect(x: leading, y: slice.minY, width: Self.edgeWidth, height: slice.height)), with: .color(theme.colors.glitchWarm.opacity(0.85 * strength)))
        context.fill(Path(CGRect(x: 0, y: slice.maxY - 1, width: width * strength, height: 1)), with: .color(theme.colors.glitchCool.opacity(0.7 * strength)))
    }
}

@MainActor
private enum WindowSnapshot {
    private static var reuseWindow: TimeInterval { 0.1 }
    private static var recent: (image: UIImage, takenAt: Date)?

    static func image(of rect: CGRect) -> UIImage? {
        guard rect.width > 0, rect.height > 0, let window = windowImage() else { return nil }
        let scale = window.scale
        let pixels = CGRect(x: rect.minX * scale, y: rect.minY * scale, width: rect.width * scale, height: rect.height * scale)
        guard let cropped = window.cgImage?.cropping(to: pixels) else { return nil }
        return UIImage(cgImage: cropped, scale: scale, orientation: .up)
    }

    private static func windowImage() -> UIImage? {
        if let recent, Date.now.timeIntervalSince(recent.takenAt) < reuseWindow { return recent.image }
        guard let window = keyWindow else { return nil }
        let image = UIGraphicsImageRenderer(bounds: window.bounds).image { _ in
            window.drawHierarchy(in: window.bounds, afterScreenUpdates: false)
        }
        recent = (image, .now)
        return image
    }

    private static var keyWindow: UIWindow? {
        UIApplication.shared.connectedScenes.lazy.compactMap { ($0 as? UIWindowScene)?.keyWindow }.first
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

    static let pageShiftShare: CGFloat = 0.09

    static func pageBands(seed: Int) -> [TearBand] {
        var random = SplitMix(state: UInt64(seed) &+ 7)
        return (0..<7).map { _ in
            TearBand(
                top: random.unit(),
                height: 0.015 + random.unit() * 0.055,
                shift: (random.unit() > 0.5 ? 1 : -1) * (0.4 + random.unit() * 0.6),
                seed: random.next()
            )
        }
    }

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
