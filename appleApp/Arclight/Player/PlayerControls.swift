import ArclightPlayer
import Shared
import SwiftUI

struct PlayerControls<Engine: PlaybackEngine, Menus: View>: View {
    private static var skipSeconds: Double { 10 }
    private static var previewLift: CGFloat { 72 }

    @ObservedObject var engine: Engine
    let title: String
    let subtitle: String?
    let showsInfo: Bool
    let chapters: [Chapter]
    let trickplay: Trickplay?
    let onClose: () -> Void
    let onToggleInfo: () -> Void
    let onInteract: () -> Void
    @Binding var showsChapters: Bool
    @ViewBuilder let menus: () -> Menus
    @State private var scrubTime: Double?
    @Environment(\.theme) private var theme

    var body: some View {
        ZStack {
            scrim.ignoresSafeArea().allowsHitTesting(false)
            center
            VStack {
                titleBar
                Spacer()
                if showsChapters {
                    ChapterStrip(chapters: chapters, currentIndex: currentChapterIndex, onSelect: selectChapter)
                } else {
                    bottomBar
                }
            }
            .padding(.horizontal, Space.xl)
            .padding(.vertical, Space.s)
        }
        .foregroundStyle(.white)
    }

    private var scrim: some View {
        LinearGradient(
            stops: [
                .init(color: .black.opacity(0.6), location: 0),
                .init(color: .clear, location: 0.3),
                .init(color: .clear, location: 0.55),
                .init(color: .black.opacity(0.85), location: 1),
            ],
            startPoint: .top,
            endPoint: .bottom
        )
    }

    private var titleBar: some View {
        HStack(spacing: Space.m) {
            Button(action: onClose) { IconImage(.x, size: 24).frame(width: 44, height: 44) }
                .accessibilityLabel("Close")
            VStack(alignment: .leading, spacing: 2) {
                Text(title).textStyle(.section)
                if let subtitle {
                    Text(subtitle).textStyle(.secondary).opacity(0.78)
                }
            }
            Spacer()
        }
    }

    @ViewBuilder private var center: some View {
        if engine.isLoading {
            ProgressView().controlSize(.large).tint(theme.colors.accent)
        } else {
            HStack(spacing: 56) {
                transportButton(.r10, label: "Back 10 seconds") { engine.seek(to: engine.currentTime - Self.skipSeconds) }
                playPauseButton
                transportButton(.f10, label: "Forward 10 seconds") { engine.seek(to: engine.currentTime + Self.skipSeconds) }
            }
        }
    }

    private var playPauseButton: some View {
        Button {
            engine.togglePlayback()
            onInteract()
        } label: {
            IconImage(engine.isPlaying ? .pause : .play, size: 30)
                .foregroundStyle(theme.colors.onAccent)
                .frame(width: 76, height: 76)
                .background(theme.colors.accent, in: Circle())
                .shadow(color: .black.opacity(0.5), radius: 15, y: 10)
        }
        .accessibilityLabel(engine.isPlaying ? "Pause" : "Play")
    }

    private func transportButton(_ icon: ArclightIcon, label: String, action: @escaping () -> Void) -> some View {
        Button {
            action()
            onInteract()
        } label: {
            IconImage(icon, size: 34).frame(width: 52, height: 52)
        }
        .accessibilityLabel(label)
    }

    private var bottomBar: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            HStack(spacing: 14) {
                timeLabel(playbackTimestamp(displayedTime))
                Scrubber(value: scrubBinding, range: 0...max(engine.duration, 1), onEditingChanged: finishScrub)
                    .disabled(engine.isLoading)
                    .overlay { seekPreview }
                timeLabel("-" + playbackTimestamp(max(engine.duration - displayedTime, 0)))
            }
            HStack(spacing: Space.xs) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: Space.xs) {
                        menus()
                        PlayerChip(icon: .info, label: "Info", isActive: showsInfo, action: onToggleInfo)
                    }
                }
                .scrollBounceBehavior(.basedOnSize)
                if chapters.count > 1 {
                    PlayerChip(icon: .chapters, label: "Chapters") { showsChapters = true }
                }
            }
        }
    }

    @ViewBuilder private var seekPreview: some View {
        if let trickplay, let scrubTime {
            GeometryReader { proxy in
                let fraction = engine.duration > 0 ? scrubTime / engine.duration : 0
                let half = SeekPreview.width / 2
                SeekPreview(trickplay: trickplay, seconds: scrubTime)
                    .position(x: min(max(proxy.size.width * fraction, half), proxy.size.width - half), y: -Self.previewLift)
            }
        }
    }

    private var currentChapterIndex: Int {
        chapters.lastIndex { $0.startSeconds <= engine.currentTime } ?? 0
    }

    private func selectChapter(_ chapter: Chapter) {
        engine.seek(to: chapter.startSeconds)
        showsChapters = false
    }

    private func timeLabel(_ text: String) -> some View {
        Text(text).textStyle(.caption).monospacedDigit()
    }

    private var displayedTime: Double {
        scrubTime ?? engine.currentTime
    }

    private var scrubBinding: Binding<Double> {
        Binding(get: { displayedTime }, set: { scrubTime = $0; onInteract() })
    }

    private func finishScrub(_ isEditing: Bool) {
        onInteract()
        guard !isEditing, let scrubTime else { return }
        engine.seek(to: scrubTime)
        self.scrubTime = nil
    }

}

func playbackTimestamp(_ seconds: Double) -> String {
    let pattern: Duration.TimeFormatStyle.Pattern = seconds >= 3600 ? .hourMinuteSecond : .minuteSecond
    return Duration.seconds(seconds).formatted(.time(pattern: pattern))
}

struct PlayerChip: View {
    let icon: ArclightIcon
    let label: String
    var isActive = false
    var action: (() -> Void)?

    var body: some View {
        if let action {
            Button(action: action) { ChipLabel(icon: icon, label: label, isActive: isActive) }.buttonStyle(.plain)
        } else {
            ChipLabel(icon: icon, label: label, isActive: isActive)
        }
    }
}

struct ChipLabel: View {
    let icon: ArclightIcon
    let label: String
    let isActive: Bool
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 7) {
            IconImage(icon, size: 18)
            Text(label).textStyle(.bodyStrong)
        }
        .foregroundStyle(isActive ? theme.colors.onAccent : .white)
        .padding(.horizontal, 15)
        .frame(height: 38)
        .background(isActive ? AnyShapeStyle(theme.colors.accent) : AnyShapeStyle(.white.opacity(0.15)), in: Capsule())
    }
}
