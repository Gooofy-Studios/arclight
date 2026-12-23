import Shared
import SwiftUI

enum PlayerFeedback: Equatable {
    case seek(side: ScreenSide, seconds: Double)
    case level(side: ScreenSide, value: Double, limit: Double)
    case volume(Double)
    case fit(label: String)
    case scrub(target: Double, delta: Double)
    case fast(label: String)

    var isTransient: Bool {
        switch self {
        case .fast, .scrub: false
        default: true
        }
    }
}

struct PlayerFeedbackView: View {
    private static var edgeInset: CGFloat { 54 }
    private static var levelEdgeInset: CGFloat { 84 }

    let feedback: PlayerFeedback
    let onSetLevel: (ScreenSide, Double) -> Void

    var body: some View {
        switch feedback {
        case .seek(let side, let seconds):
            SeekFeedback(side: side, seconds: seconds)
                .frame(maxWidth: .infinity, alignment: side == .leading ? .leading : .trailing)
                .padding(.horizontal, Self.edgeInset * 2)
                .allowsHitTesting(false)
        case .level(let side, let value, let limit):
            LevelFeedback(side: side, value: value, limit: limit) { onSetLevel(side, $0) }
                .frame(maxWidth: .infinity, alignment: side == .leading ? .leading : .trailing)
                .padding(.horizontal, Self.levelEdgeInset)
        case .volume(let value):
            FeedbackPill(text: percentLabel(value), icon: .audio).frame(maxHeight: .infinity, alignment: .top).padding(.top, Space.l).allowsHitTesting(false)
        case .fit(let label):
            FeedbackPill(text: label).frame(maxHeight: .infinity, alignment: .top).padding(.top, Space.l).allowsHitTesting(false)
        case .scrub(let target, let delta):
            FeedbackPill(text: playbackTimestamp(target), detail: SwipeSeek.shared.deltaLabel(seconds: delta))
                .frame(maxHeight: .infinity, alignment: .top)
                .padding(.top, Space.l)
                .allowsHitTesting(false)
        case .fast(let label):
            FeedbackPill(text: label, icon: .play).frame(maxHeight: .infinity, alignment: .top).padding(.top, Space.l).allowsHitTesting(false)
        }
    }
}

private func percentLabel(_ value: Double) -> String {
    "\(Int((value * 100).rounded()))%"
}

private struct SeekFeedback: View {
    private static var size: CGFloat { 64 }
    private static var arc: Double { 0.25 }

    let side: ScreenSide
    let seconds: Double

    var body: some View {
        RingLabel(text: skipLabel(seconds: seconds, isForward: side == .trailing), size: Self.size, progress: Self.arc, textSize: 15)
    }
}

private struct LevelFeedback: View {
    private static var bandCount: Int { 11 }
    private static var bandWidth: CGFloat { 28 }
    private static var bandHeight: CGFloat { 7 }
    private static var bandGap: CGFloat { 5 }
    private static var fullLevel: Double { 1.005 }

    let side: ScreenSide
    let value: Double
    let limit: Double
    let onSetLevel: (Double) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: Space.xs) {
            IconImage(side.adjustsBrightness ? .sun : .audio, size: 18).foregroundStyle(.white)
            VStack(spacing: Self.bandGap) {
                ForEach((0..<Self.bandCount).reversed(), id: \.self) { band in
                    RoundedRectangle(cornerRadius: 2)
                        .fill(color(band))
                        .frame(width: Self.bandWidth, height: Self.bandHeight)
                        .shadow(color: isLit(band) ? theme.colors.ringGlow : .clear, radius: 2)
                }
            }
            .contentShape(.rect)
            .gesture(DragGesture(minimumDistance: 0).onChanged { onSetLevel((1 - $0.location.y / bandsHeight) * limit) })
            Text(percentLabel(value)).textStyle(.caption).monospacedDigit().foregroundStyle(.white)
        }
        .accessibilityElement()
        .accessibilityLabel(side.adjustsBrightness ? "Brightness" : "Volume")
        .accessibilityValue("\(Int(value * 100)) percent")
    }

    private var bandsHeight: CGFloat {
        Self.bandHeight * CGFloat(Self.bandCount) + Self.bandGap * CGFloat(Self.bandCount - 1)
    }

    private func share(_ band: Int) -> Double {
        Double(band + 1) / Double(Self.bandCount)
    }

    private func isLit(_ band: Int) -> Bool {
        share(band) <= value / limit + 0.001
    }

    private func color(_ band: Int) -> Color {
        guard isLit(band) else { return theme.colors.text.opacity(0.13) }
        let boosted = limit > Self.fullLevel && share(band) > 1 / limit + 0.001
        return boosted ? theme.colors.accent : theme.colors.accentBright
    }
}

private struct FeedbackPill: View {
    let text: String
    var detail: String?
    var icon: ArclightIcon?

    var body: some View {
        HStack(spacing: 6) {
            Text(text).textStyle(.bodyStrong).monospacedDigit()
            if let detail { Text(detail).textStyle(.secondary).monospacedDigit().opacity(0.75) }
            if let icon { IconImage(icon, size: 14) }
        }
        .foregroundStyle(.white)
        .padding(.horizontal, Space.m)
        .padding(.vertical, Space.xs)
        .background(.black.opacity(0.5), in: Capsule())
        .background(.ultraThinMaterial.opacity(0.6), in: Capsule())
    }
}
