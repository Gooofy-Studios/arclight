import ArclightPlayer
import Shared
import SwiftUI

struct PlayerControlActions {
    let close: () -> Void
    let interact: () -> Void
    let openPanel: (PlayerPanelKind) -> Void
    let showChapters: () -> Void
    let lock: () -> Void
    let rotate: () -> Void
    let cycleFit: () -> Void
    let pictureInPicture: () -> Void
    let skip: (Double) -> Void
}

struct PlayerControls<Engine: PlaybackEngine>: View {
    private static var previewLift: CGFloat { 72 }
    private static var edgeInset: CGFloat { 16 }

    @ObservedObject var engine: Engine
    let context: PlayerContext
    let isPortrait: Bool
    let speed: Double
    let showsChapters: Bool
    let actions: PlayerControlActions
    @State private var scrubTime: Double?
    @Environment(\.theme) private var theme

    var body: some View {
        ZStack {
            scrim.ignoresSafeArea().allowsHitTesting(false)
            if engine.isLoading {
                ProgressView().controlSize(.large).tint(theme.colors.accent)
            }
            Group {
                sideButtons
                VStack(spacing: Space.xs) {
                    topBar
                    Spacer()
                    if showsChapters {
                        ChapterStrip(chapters: context.chapters, currentIndex: currentChapterIndex, onSelect: selectChapter)
                    } else {
                        bottomBar
                    }
                }
                .padding(.top, Space.xs)
                .padding(.bottom, isPortrait ? Space.s : Space.xxs)
            }
            .padding(.horizontal, Self.edgeInset)
        }
        .foregroundStyle(.white)
    }

    private var scrim: some View {
        LinearGradient(
            stops: [
                .init(color: .black.opacity(0.65), location: 0),
                .init(color: .clear, location: 0.32),
                .init(color: .clear, location: 0.52),
                .init(color: .black.opacity(0.85), location: 1),
            ],
            startPoint: .top,
            endPoint: .bottom
        )
    }

    @ViewBuilder private var topBar: some View {
        if isPortrait {
            VStack(alignment: .trailing, spacing: Space.s) {
                titleRow
                topButtons
            }
        } else {
            HStack(spacing: Space.s) {
                titleRow
                topButtons
            }
        }
    }

    private var titleRow: some View {
        HStack(spacing: Space.s) {
            RoundPlayerButton(icon: .x, label: "Close", action: actions.close)
            VStack(alignment: .leading, spacing: 2) {
                Text(context.plan.item.headline).textStyle(.section).lineLimit(1)
                if let subtitle = context.plan.item.playerSubtitle {
                    Text(subtitle).textStyle(.secondary).opacity(0.8).lineLimit(1)
                }
            }
            Spacer(minLength: 0)
        }
    }

    private var topButtons: some View {
        HStack(spacing: 10) {
            if let rate = engine.downloadBytesPerSecond {
                Text(TransferRate.shared.label(bytesPerSecond: rate))
                    .textStyle(.caption)
                    .monospacedDigit()
                    .opacity(0.75)
            }
            RoutePickerButton()
            RoundPlayerButton(icon: .pip, label: "Picture in picture", action: actions.pictureInPicture)
            RoundPlayerButton(icon: .fit, label: "Picture fit", action: actions.cycleFit)
        }
    }

    private var sideButtons: some View {
        HStack {
            RoundPlayerButton(icon: .lock, label: "Lock controls", action: actions.lock)
            Spacer()
            RoundPlayerButton(icon: .rotate, label: "Rotate", action: actions.rotate)
        }
    }

    private var bottomBar: some View {
        VStack(spacing: isPortrait ? Space.s : Space.xxs) {
            timeline
            if isPortrait {
                transport
                HStack {
                    leadingTools
                    Spacer()
                    trailingTools
                }
            } else {
                ZStack {
                    HStack {
                        leadingTools
                        Spacer()
                        trailingTools
                    }
                    transport
                }
            }
        }
    }

    private var timeline: some View {
        HStack(spacing: Space.s) {
            timeLabel(playbackTimestamp(displayedTime))
            Scrubber(
                value: scrubBinding,
                range: 0...max(engine.duration, 1),
                buffered: engine.bufferedTime,
                onEditingChanged: finishScrub
            )
            .disabled(engine.isLoading)
            .overlay { seekPreview }
            timeLabel("-" + playbackTimestamp(max(engine.duration - displayedTime, 0)))
        }
    }

    private var transport: some View {
        HStack(spacing: isPortrait ? 22 : 18) {
            if showsEpisodeButtons, context.previousItem != nil {
                BarPlayerButton(icon: .previous, label: "Previous episode", size: 26, action: context.actions.playPrevious)
            }
            if context.controls.showsSkipButtons {
                SkipButton(seconds: skipSeconds, isForward: false) { actions.skip(-skipSeconds) }
            }
            PlayPauseButton(isPlaying: engine.isPlaying) {
                engine.togglePlayback()
                actions.interact()
            }
            if context.controls.showsSkipButtons {
                SkipButton(seconds: skipSeconds, isForward: true) { actions.skip(skipSeconds) }
            }
            if showsEpisodeButtons, context.nextItem != nil {
                BarPlayerButton(icon: .next, label: "Next episode", size: 26, action: context.actions.playFollowing)
            }
        }
    }

    private var leadingTools: some View {
        HStack(spacing: Space.xs) {
            if context.chapters.count > 1 {
                BarPlayerButton(icon: .chapters, label: "Chapters", action: actions.showChapters)
            }
            SpeedButton(speed: speed) { actions.openPanel(.speed) }
        }
    }

    private var trailingTools: some View {
        HStack(spacing: Space.xs) {
            if !context.plan.subtitleTracks.isEmpty {
                BarPlayerButton(icon: .cc, label: "Subtitles", isActive: context.subtitles.streamIndex != nil) { actions.openPanel(.subtitles) }
            }
            BarPlayerButton(icon: .audio, label: "Audio") { actions.openPanel(.audio) }
            BarPlayerButton(icon: .gear, label: "Settings") { actions.openPanel(.settings) }
        }
    }

    private var showsEpisodeButtons: Bool {
        context.controls.showsEpisodeButtons
    }

    private var skipSeconds: Double {
        Double(context.controls.skipSeconds)
    }

    @ViewBuilder private var seekPreview: some View {
        if let trickplay = context.trickplay, let scrubTime {
            GeometryReader { proxy in
                let fraction = engine.duration > 0 ? scrubTime / engine.duration : 0
                let half = SeekPreview.width / 2
                SeekPreview(trickplay: trickplay, seconds: scrubTime)
                    .position(x: min(max(proxy.size.width * fraction, half), proxy.size.width - half), y: -Self.previewLift)
            }
        }
    }

    private var currentChapterIndex: Int {
        context.chapters.lastIndex { $0.startSeconds <= engine.currentTime } ?? 0
    }

    private func selectChapter(_ chapter: Chapter) {
        engine.seek(to: chapter.startSeconds)
        actions.showChapters()
    }

    private func timeLabel(_ text: String) -> some View {
        Text(text).textStyle(.caption).monospacedDigit()
    }

    private var displayedTime: Double {
        scrubTime ?? engine.currentTime
    }

    private var scrubBinding: Binding<Double> {
        Binding(get: { displayedTime }, set: { scrubTime = $0; actions.interact() })
    }

    private func finishScrub(_ isEditing: Bool) {
        actions.interact()
        guard !isEditing, let scrubTime else { return }
        engine.seek(to: scrubTime)
        self.scrubTime = nil
    }
}

private struct SkipButton: View {
    private static var numberSize: CGFloat { 9 }

    let seconds: Double
    let isForward: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            IconImage(isForward ? .skipAhead : .skipBack, size: 30)
                .overlay {
                    Text("\(Int(seconds))").font(.custom(TextToken.caption.fontFamily, fixedSize: Self.numberSize)).fontWeight(.bold).monospacedDigit()
                }
                .frame(width: PlayerButtonSize.bar + 4, height: PlayerButtonSize.bar + 4)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(isForward ? "Forward \(Int(seconds)) seconds" : "Back \(Int(seconds)) seconds")
    }
}

func playbackTimestamp(_ seconds: Double) -> String {
    let pattern: Duration.TimeFormatStyle.Pattern = seconds >= 3600 ? .hourMinuteSecond : .minuteSecond
    return Duration.seconds(seconds).formatted(.time(pattern: pattern))
}
