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
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            IconImage(icon, size: 21)
                .foregroundStyle(isActive ? theme.colors.onAccent : .white)
                .frame(width: PlayerButtonSize.round, height: PlayerButtonSize.round)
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
                .frame(width: PlayerButtonSize.bar, height: PlayerButtonSize.bar)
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
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            IconImage(isPlaying ? .pause : .play, size: 24)
                .foregroundStyle(theme.colors.onAccent)
                .frame(width: PlayerButtonSize.playWidth, height: PlayerButtonSize.playHeight)
                .background(theme.colors.accent, in: Capsule())
                .shadow(color: .black.opacity(0.45), radius: 12, y: 8)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(isPlaying ? "Pause" : "Play")
    }
}

struct RoutePickerButton: View {
    let onPresentingChange: (Bool) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        RoutePicker(activeTint: UIColor(theme.colors.accent), onPresentingChange: onPresentingChange)
            .frame(width: PlayerButtonSize.round, height: PlayerButtonSize.round)
            .background(.white.opacity(0.14), in: Circle())
            .background(.ultraThinMaterial.opacity(0.6), in: Circle())
            .accessibilityLabel("Cast")
    }
}

private struct RoutePicker: UIViewRepresentable {
    let activeTint: UIColor
    let onPresentingChange: (Bool) -> Void

    func makeCoordinator() -> Coordinator {
        Coordinator(onPresentingChange: onPresentingChange)
    }

    func makeUIView(context: Context) -> AVRoutePickerView {
        let picker = AVRoutePickerView()
        picker.tintColor = .white
        picker.prioritizesVideoDevices = true
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIView(_ picker: AVRoutePickerView, context: Context) {
        picker.activeTintColor = activeTint
        context.coordinator.onPresentingChange = onPresentingChange
    }

    final class Coordinator: NSObject, AVRoutePickerViewDelegate {
        var onPresentingChange: (Bool) -> Void

        init(onPresentingChange: @escaping (Bool) -> Void) {
            self.onPresentingChange = onPresentingChange
        }

        func routePickerViewWillBeginPresentingRoutes(_ routePickerView: AVRoutePickerView) {
            onPresentingChange(true)
        }

        func routePickerViewDidEndPresentingRoutes(_ routePickerView: AVRoutePickerView) {
            onPresentingChange(false)
        }
    }
}
