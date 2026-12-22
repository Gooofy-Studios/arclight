import AVKit
import Shared
import SwiftUI

enum PlayerButtonSize {
    static var round: CGFloat { 48 }
    static var bar: CGFloat { 48 }
    static var barIcon: CGFloat { 28 }
    static var playWidth: CGFloat { 78 }
    static var playHeight: CGFloat { 58 }
}

struct RoundPlayerButton: View {
    let icon: ArclightIcon
    let label: String
    var isActive = false
    var diameter = PlayerButtonSize.round
    var extraTouch: CGFloat = 0
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            IconImage(icon, size: diameter * 0.5)
                .foregroundStyle(isActive ? theme.colors.onAccent : .white)
                .frame(width: diameter, height: diameter)
                .background(isActive ? AnyShapeStyle(theme.colors.accent) : AnyShapeStyle(.white.opacity(0.14)), in: Circle())
                .background(.ultraThinMaterial.opacity(isActive ? 0 : 0.6), in: Circle())
                .pointerHighlight(Circle())
                .padding(extraTouch)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .padding(-extraTouch)
        .accessibilityLabel(label)
    }
}

struct BarPlayerButton: View {
    let icon: ArclightIcon
    let label: String
    var size = PlayerButtonSize.barIcon
    var isActive = false
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            IconImage(icon, size: size)
                .foregroundStyle(isActive ? theme.colors.accent : .white)
                .frame(width: max(PlayerButtonSize.bar, size + 16), height: max(PlayerButtonSize.bar, size + 16))
                .pointerHighlight(Circle())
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
                .pointerHighlight()
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Playback speed")
    }
}

struct PlayPauseButton: View {
    let isPlaying: Bool
    let progress: Double
    var scale: CGFloat = 1
    let action: () -> Void

    var body: some View {
        PillPlayButton(
            width: PlayerButtonSize.playWidth * scale,
            height: PlayerButtonSize.playHeight * scale,
            progress: progress,
            mark: isPlaying ? .pause : .play,
            action: action
        )
    }
}
