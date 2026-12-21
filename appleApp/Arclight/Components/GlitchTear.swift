import SwiftUI

struct GlitchStyle {
    let duration: Duration
    let peak: Double
    var fringe = 0.6

    static let full = GlitchStyle(duration: .milliseconds(250), peak: 1)
    static let light = GlitchStyle(duration: .milliseconds(180), peak: 0.5)
    static let blip = GlitchStyle(duration: .milliseconds(250), peak: 1, fringe: 0.85)
}

struct GlitchPulse {
    var strength: Double = 0
    var sweep: Double = 1
    var fringe = GlitchStyle.full.fringe

    var isRunning: Bool { sweep < 1 }

    init() {}

    init(start: Date?, style: GlitchStyle, at date: Date) {
        guard let start else { return }
        let length = Double(style.duration.components.attoseconds) / 1e18 + Double(style.duration.components.seconds)
        sweep = min(1, date.timeIntervalSince(start) / length)
        strength = Self.strength(at: sweep) * style.peak
        fringe = style.fringe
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
    func glitchArrival<Key: Equatable>(on key: Key, isEnabled: Bool = true, style: GlitchStyle = .full) -> some View {
        modifier(GlitchArrival(key: key, isEnabled: isEnabled, style: style))
    }

    func contentTear<Key: Equatable>(on key: Key, isEnabled: Bool = true) -> some View {
        modifier(ContentTear(seed: tearSeed(key)))
            .modifier(PulseOnChange(key: key, isEnabled: isEnabled, style: .blip))
    }

    func idleTear() -> some View {
        modifier(IdleTear())
    }
}

private struct IdleTear: ViewModifier {
    private static var pause: ClosedRange<Double> { 3...6 }

    @State private var tears = 0
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    func body(content: Content) -> some View {
        content
            .contentTear(on: tears)
            .task { await tearNowAndThen() }
    }

    private func tearNowAndThen() async {
        guard !reducesMotion else { return }
        while (try? await Task.sleep(for: .seconds(Double.random(in: Self.pause)))) != nil {
            tears += 1
        }
    }
}

private struct GlitchArrival<Key: Equatable>: ViewModifier {
    let key: Key
    let isEnabled: Bool
    let style: GlitchStyle
    @State private var frame: CGRect = .zero
    @State private var snapshot: UIImage?

    func body(content: Content) -> some View {
        content
            .overlay { if let snapshot { PageTear(snapshot: snapshot, seed: tearSeed(key)) } }
            .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { frame = $0 }
            .modifier(PulseOnChange(key: key, isEnabled: isEnabled, style: style, onStart: captureSnapshot))
    }

    private func captureSnapshot() {
        snapshot = WindowSnapshot.image(of: frame)
    }
}

private struct ContentTear: ViewModifier {
    let seed: Int
    @Environment(\.theme) private var theme
    @Environment(\.glitchPulse) private var pulse

    private static var fringeOffset: CGFloat { 3 }

    func body(content: Content) -> some View {
        if pulse.isRunning {
            let bands = TearBand.chunkBands(seed: seed)
            content
                .mask { BandMask(bands: bands, isInverted: true) }
                .overlay {
                    ForEach(bands.indices, id: \.self) { index in
                        shiftedSlice(of: content, band: bands[index])
                    }
                }
        } else {
            content
        }
    }

    private func shiftedSlice(of content: Content, band: TearBand) -> some View {
        let strength = pulse.strength
        return ZStack {
            fringe(of: content, color: theme.colors.glitchWarm, offset: -Self.fringeOffset)
            fringe(of: content, color: theme.colors.glitchCool, offset: Self.fringeOffset)
            content
        }
        .visualEffect { effect, proxy in
            effect.offset(x: band.shift * strength * TearBand.shiftDistance(width: proxy.size.width))
        }
        .mask { BandMask(bands: [band], isInverted: false) }
        .accessibilityHidden(true)
        .allowsHitTesting(false)
    }

    private func fringe(of content: Content, color: Color, offset: CGFloat) -> some View {
        content
            .colorMultiply(color)
            .blendMode(.screen)
            .opacity(pulse.fringe * pulse.strength)
            .offset(x: offset)
    }
}

private struct BandMask: View {
    let bands: [TearBand]
    let isInverted: Bool

    var body: some View {
        Canvas { context, size in
            let slices = Path { path in bands.forEach { path.addRect($0.slice(in: size)) } }
            if isInverted {
                var page = Path(CGRect(origin: .zero, size: size))
                page.addPath(slices)
                context.fill(page, with: .color(.black), style: FillStyle(eoFill: true))
            } else {
                context.fill(slices, with: .color(.black))
            }
        }
    }
}

extension EnvironmentValues {
    @Entry fileprivate var glitchPulse = GlitchPulse()
    @Entry var glitchesArtwork = true
}

private struct PulseOnChange<Key: Equatable>: ViewModifier {
    let key: Key
    let isEnabled: Bool
    let style: GlitchStyle
    var onStart: () -> Void = {}
    @State private var start: Date?
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    func body(content: Content) -> some View {
        TimelineView(.animation(paused: start == nil)) { timeline in
            content.environment(\.glitchPulse, GlitchPulse(start: start, style: style, at: timeline.date))
        }
        .onChange(of: key) {
            guard isEnabled, !reducesMotion else { return }
            onStart()
            start = .now
            Task {
                try? await Task.sleep(for: style.duration)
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
    private static var minBandHeight: CGFloat { 3 }
    private static var minShift: CGFloat { 10 }

    var body: some View {
        if pulse.isRunning { tear }
    }

    private var tear: some View {
        Canvas { context, size in
            let image = context.resolve(Image(uiImage: snapshot))
            let page = CGRect(origin: .zero, size: size)
            for band in TearBand.pageBands(seed: seed) {
                let slice = CGRect(x: 0, y: band.top * size.height, width: size.width, height: max(band.height * size.height, Self.minBandHeight))
                let shifted = page.offsetBy(dx: band.shift * strength * max(size.width * TearBand.pageShiftShare, Self.minShift), dy: 0)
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
            fringe.opacity = pulse.fringe * strength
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

private struct TearBand {
    let top: CGFloat
    let height: CGFloat
    let shift: CGFloat

    static let pageShiftShare: CGFloat = 0.09
    private static let chunkShiftShare: CGFloat = 0.12
    private static let minChunkShift: CGFloat = 12
    private static let minChunkHeight: CGFloat = 4

    static func shiftDistance(width: CGFloat) -> CGFloat {
        max(width * chunkShiftShare, minChunkShift)
    }

    func slice(in size: CGSize) -> CGRect {
        CGRect(x: -size.width, y: top * size.height, width: size.width * 3, height: max(height * size.height, Self.minChunkHeight))
    }

    static func chunkBands(seed: Int) -> [TearBand] {
        var random = SplitMix(state: UInt64(seed) &+ 13)
        return (0..<4).map { index in
            TearBand(
                top: (CGFloat(index) + random.unit() * 0.6) / 4,
                height: 0.08 + random.unit() * 0.14,
                shift: (random.unit() > 0.5 ? 1 : -1) * (0.5 + random.unit() * 0.5)
            )
        }
    }

    static func pageBands(seed: Int) -> [TearBand] {
        var random = SplitMix(state: UInt64(seed) &+ 7)
        return (0..<7).map { _ in
            TearBand(
                top: random.unit(),
                height: 0.015 + random.unit() * 0.055,
                shift: (random.unit() > 0.5 ? 1 : -1) * (0.4 + random.unit() * 0.6)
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
