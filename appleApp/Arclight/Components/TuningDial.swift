import SwiftUI

struct TuningDial: View, Animatable {
    let count: Int
    var needle: Double
    @Environment(\.theme) private var theme

    private static let tickWidth: CGFloat = 2
    private static let needleHeight: CGFloat = 22
    private static let majorTick: CGFloat = 12
    private static let minorTick: CGFloat = 7
    private static let majorEvery = 3

    var animatableData: Double {
        get { needle }
        set { needle = newValue }
    }

    var body: some View {
        GeometryReader { proxy in
            let gap = count > 1 ? (proxy.size.width - Self.tickWidth) / CGFloat(count - 1) : 0
            ZStack(alignment: .bottomLeading) {
                ForEach(0..<count, id: \.self) { tick in
                    if Double(tick) != needle {
                        Capsule()
                            .fill(theme.colors.text.opacity(0.35))
                            .frame(width: Self.tickWidth, height: tick % Self.majorEvery == 0 ? Self.majorTick : Self.minorTick)
                            .offset(x: CGFloat(tick) * gap)
                    }
                }
                needleMark(at: min(max(needle, 0), last), gap: gap).opacity(1 - wrap)
                if wrap > 0 { needleMark(at: 0, gap: gap).opacity(wrap) }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading)
        }
        .frame(height: Self.needleHeight)
    }

    private var last: Double { Double(max(count - 1, 0)) }
    private var wrap: Double { min(max(needle - last, 0), 1) }

    private func needleMark(at spot: Double, gap: CGFloat) -> some View {
        Capsule()
            .fill(theme.colors.accentBright)
            .frame(width: Self.tickWidth, height: Self.needleHeight)
            .shadow(color: theme.colors.accentBright, radius: 5)
            .offset(x: CGFloat(spot) * gap)
    }
}
