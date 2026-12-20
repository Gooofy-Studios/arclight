import SwiftUI

struct Filament: View {
    let fraction: Double
    var thickness: CGFloat = 3
    @Environment(\.theme) private var theme

    var body: some View {
        GeometryReader { proxy in
            let width = proxy.size.width * min(max(fraction, 0), 1)
            ZStack(alignment: .leading) {
                Capsule().fill(theme.colors.filamentTrack)
                if width > 0 {
                    Capsule()
                        .fill(LinearGradient(stops: fillStops, startPoint: .leading, endPoint: .trailing))
                        .frame(width: width)
                        .shadow(color: theme.colors.filamentGlow, radius: thickness * 1.5)
                }
            }
        }
        .frame(height: thickness)
    }

    private var fillStops: [Gradient.Stop] {
        [
            .init(color: theme.colors.filamentFill.opacity(0.33), location: 0),
            .init(color: theme.colors.filamentFill, location: 0.6),
            .init(color: theme.colors.ringArc, location: 1),
        ]
    }
}
