import AVKit
import Shared
import SwiftUI

enum PlayerButtonSize {
    static var round: CGFloat { 40 }
    static var bar: CGFloat { 40 }
    static var playWidth: CGFloat { 70 }
    static var playHeight: CGFloat { 52 }
}

struct RoundPlayerButton: View {
    let icon: ArclightIcon
    let label: String
    var isActive = false
    var diameter = PlayerButtonSize.round
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            IconImage(icon, size: diameter * 0.52)
                .foregroundStyle(isActive ? theme.colors.onAccent : .white)
                .frame(width: diameter, height: diameter)
                .background(isActive ? AnyShapeStyle(theme.colors.accent) : AnyShapeStyle(.white.opacity(0.14)), in: Circle())
                .background(.ultraThinMaterial.opacity(isActive ? 0 : 0.6), in: Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}

struct BarPlayerButton: View {
    let icon: ArclightIcon
    let label: String
    var size: CGFloat = 24
    var isActive = false
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            IconImage(icon, size: size)
                .foregroundStyle(isActive ? theme.colors.accent : .white)
                .frame(width: max(PlayerButtonSize.bar, size + 16), height: max(PlayerButtonSize.bar, size + 16))
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}

struct SpeedButton: View {
    let speed: Double
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            Text(PlaybackSpeed.shared.shortLabel(speed: speed))
                .textStyle(.bodyStrong)
                .monospacedDigit()
                .foregroundStyle(speed == PlaybackSpeed.shared.NORMAL ? .white : theme.colors.accent)
                .frame(minWidth: PlayerButtonSize.bar, minHeight: PlayerButtonSize.bar)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Playback speed")
    }
}

struct PlayPauseButton: View {
    let isPlaying: Bool
    var scale: CGFloat = 1
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            IconImage(isPlaying ? .pause : .play, size: 24 * scale)
                .foregroundStyle(theme.colors.onAccent)
                .frame(width: PlayerButtonSize.playWidth * scale, height: PlayerButtonSize.playHeight * scale)
                .background(theme.colors.accent, in: Capsule())
                .shadow(color: .black.opacity(0.45), radius: 12, y: 8)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(isPlaying ? "Pause" : "Play")
    }
}
