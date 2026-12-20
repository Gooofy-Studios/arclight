import Shared
import SwiftUI

struct PauseScreen: View {
    private static var logoHeight: CGFloat { 64 }
    private static var logoWidth: CGFloat { 360 }
    private static var playSize: CGFloat { 64 }
    private static var inset: CGFloat { 28 }

    let item: MediaItem
    let position: Double
    let duration: Double
    let speed: Double
    let onPlay: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        ZStack(alignment: .bottom) {
            Color.black.opacity(0.5).allowsHitTesting(false)
            SlowStatic()
            GeometryReader { proxy in
                PauseClockFace(watched: watched, remaining: max(duration - position, 0) / speed, isCompact: proxy.size.height < 500)
                    .padding(.bottom, 70)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            .allowsHitTesting(false)
            HStack(alignment: .bottom) {
                ident.allowsHitTesting(false)
                Spacer(minLength: Space.l)
                Button(action: onPlay) { RingPlay(size: Self.playSize, progress: watched) }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Play")
            }
            .padding(Self.inset)
        }
        .ignoresSafeArea(edges: .horizontal)
    }

    private var watched: Double {
        duration > 0 ? position / duration : 0
    }

    private var ident: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            Text("Paused".uppercased())
                .textStyle(.caption)
                .fontWeight(.bold)
                .tracking(1.4)
                .foregroundStyle(theme.colors.onAccent)
                .padding(.horizontal, 7)
                .padding(.vertical, 2)
                .background(theme.colors.accent, in: .rect(cornerRadius: 5))
            if let logo = item.logoUrl {
                LogoImage(url: logo, maxHeight: Self.logoHeight, alignment: .leading, maxWidth: Self.logoWidth)
            } else {
                Text(item.headline).textStyle(.largeTitle).foregroundStyle(.white).lineLimit(2)
            }
            Text(item.pausedLabel(remainingSeconds: max(duration - position, 0)))
                .textStyle(.secondary)
                .foregroundStyle(.white.opacity(0.8))
        }
    }
}

private struct PauseClockFace: View {
    private static var dialTicks: Int { 28 }
    private static var tiles: DigitTileSize { DigitTileSize(width: 44, height: 68, fontSize: 52) }
    private static var compactTiles: DigitTileSize { DigitTileSize(width: 34, height: 52, fontSize: 40) }

    let watched: Double
    let remaining: Double
    let isCompact: Bool
    @Environment(\.theme) private var theme

    var body: some View {
        TimelineView(.everyMinute) { timeline in
            VStack(spacing: 0) {
                RollingDigits(text: timeline.date.formatted(date: .omitted, time: .shortened), size: isCompact ? Self.compactTiles : Self.tiles)
                TuningDial(count: Self.dialTicks, needle: (watched * Double(Self.dialTicks - 1)).rounded())
                    .frame(width: isCompact ? 300 : 420)
                    .padding(.top, 22)
                Text("Ends at \(timeline.date.addingTimeInterval(remaining).formatted(date: .omitted, time: .shortened))".uppercased())
                    .font(.system(size: 13, design: .monospaced))
                    .tracking(2.6)
                    .foregroundStyle(theme.colors.accentBright)
                    .padding(.top, 18)
            }
        }
    }
}

private struct SlowStatic: View {
    private static var seeds: [UInt32] { [11, 23, 37] }
    private static var frameTime: Duration { .milliseconds(420) }

    @State private var frame = 0
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        ZStack {
            ForEach(Array(Self.seeds.enumerated()), id: \.offset) { index, seed in
                StaticTexture(density: 0.25, alpha: 0.3, seed: seed).opacity(index == frame ? 1 : 0)
            }
        }
        .ignoresSafeArea()
        .allowsHitTesting(false)
        .task(id: reducesMotion) { await cycle() }
    }

    private func cycle() async {
        while !reducesMotion, !Task.isCancelled {
            try? await Task.sleep(for: Self.frameTime)
            frame = (frame + 1) % Self.seeds.count
        }
    }
}
