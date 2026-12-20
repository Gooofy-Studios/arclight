import Shared
import SwiftUI

enum PlayerFeedback: Equatable {
    case seek(side: ScreenSide, seconds: Double)
    case level(side: ScreenSide, value: Double, limit: Double)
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
                .padding(.horizontal, Self.edgeInset)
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

private struct SeekFeedback: View {
    let side: ScreenSide
    let seconds: Double

    var body: some View {
        VStack(spacing: 6) {
            IconImage(side == .leading ? .skipBack : .skipAhead, size: 32)
                .frame(width: 64, height: 64)
                .background(.white.opacity(0.14), in: Circle())
                .background(.ultraThinMaterial.opacity(0.6), in: Circle())
            Text("\(side == .leading ? "−" : "+")\(Int(seconds)) s").textStyle(.bodyStrong).monospacedDigit()
        }
        .foregroundStyle(.white)
    }
}

private struct LevelFeedback: View {
    private static var trackWidth: CGFloat { 6 }

    let side: ScreenSide
    let value: Double
    let limit: Double
    let onSetLevel: (Double) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: 10) {
            Text("\(Int((value * 100).rounded()))%").textStyle(.caption).monospacedDigit()
            GeometryReader { proxy in
                ZStack(alignment: .bottom) {
                    Capsule().fill(.white.opacity(0.22))
                    Capsule().fill(isBoosted ? theme.colors.accent : .white).frame(height: proxy.size.height * value / limit)
                }
                .frame(width: Self.trackWidth)
                .frame(maxWidth: .infinity)
                .contentShape(.rect)
                .gesture(DragGesture(minimumDistance: 0).onChanged { onSetLevel((1 - $0.location.y / proxy.size.height) * limit) })
            }
            IconImage(side.adjustsBrightness ? .sun : .audio, size: 20)
        }
        .foregroundStyle(.white)
        .padding(.vertical, Space.s)
        .frame(width: 46, height: 200)
        .background(.black.opacity(0.45), in: Capsule())
        .background(.ultraThinMaterial.opacity(0.6), in: Capsule())
        .accessibilityElement()
        .accessibilityLabel(side.adjustsBrightness ? "Brightness" : "Volume")
        .accessibilityValue("\(Int(value * 100)) percent")
    }

    private var isBoosted: Bool { value > 1.005 }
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
