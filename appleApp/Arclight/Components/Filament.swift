import Shared
import SwiftUI

struct Filament: View {
    let fraction: Double
    var thickness: CGFloat = 3
    var buffered: Double = 0
    var tipSize: CGFloat?
    var glow: Double = 1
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
                        .shadow(color: theme.colors.filamentGlow, radius: thickness * 1.5 * glow)
                        .shadow(color: theme.colors.accentBright.opacity(min(glow - 1, 1)), radius: thickness * 2 * glow)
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

struct EpisodeFilament: View {
    let item: MediaItem
    var isCurrent = false

    var body: some View {
        if let fraction = item.filamentFraction {
            ChargingFilament(fraction: fraction.doubleValue, isFinished: item.userData.played, glows: isCurrent)
        }
    }
}

struct ChargingFilament: View {
    private static var charge: Double { 0.35 }
    private static var settle: Double { 0.6 }
    private static var currentGlow: Double { 1.8 }
    private static var flashGlow: Double { 2.5 }

    let fraction: Double
    let isFinished: Bool
    var glows = false
    @State private var flash = 0.0
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        Filament(fraction: fraction, glow: (glows ? Self.currentGlow : 1) + flash * Self.flashGlow)
            .animation(reducesMotion ? nil : .easeOut(duration: Self.charge), value: fraction)
            .onChange(of: isFinished) { _, isFinished in
                guard isFinished, !reducesMotion else { return }
                flashOnceCharged()
            }
    }

    private func flashOnceCharged() {
        Task {
            try? await Task.sleep(for: .seconds(Self.charge))
            flash = 1
            withAnimation(.easeOut(duration: Self.settle)) { flash = 0 }
        }
    }
}
