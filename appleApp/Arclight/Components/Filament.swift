import SwiftUI

struct Filament: View {
    let fraction: Double
    var thickness: CGFloat = 3
    var buffered: Double = 0
    var tipSize: CGFloat?
    @Environment(\.theme) private var theme

    var body: some View {
        GeometryReader { proxy in
            let width = proxy.size.width * clamped(fraction)
            ZStack(alignment: .leading) {
                Capsule().fill(theme.colors.filamentTrack)
                if buffered > fraction {
                    Capsule().fill(theme.colors.filamentTrack).frame(width: proxy.size.width * clamped(buffered))
                }
                if width > 0 {
                    Capsule()
                        .fill(LinearGradient(stops: fillStops, startPoint: .leading, endPoint: .trailing))
                        .frame(width: width)
                        .shadow(color: theme.colors.filamentGlow, radius: thickness * 1.5)
                }
                if let tipSize {
                    tip(tipSize).position(x: width, y: thickness / 2)
                }
            }
        }
        .frame(height: thickness)
    }

    private func tip(_ size: CGFloat) -> some View {
        Circle()
            .fill(theme.colors.ringMark)
            .padding(size * 0.275)
            .background(theme.colors.ringArc, in: Circle())
            .frame(width: size, height: size)
            .shadow(color: theme.colors.filamentGlow, radius: size * 0.4)
    }

    private var fillStops: [Gradient.Stop] {
        [
            .init(color: theme.colors.filamentFill.opacity(0.33), location: 0),
            .init(color: theme.colors.filamentFill, location: 0.6),
            .init(color: theme.colors.ringArc, location: 1),
        ]
    }

    private func clamped(_ value: Double) -> CGFloat {
        CGFloat(min(max(value, 0), 1))
    }
}
