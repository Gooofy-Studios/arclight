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
    private static var edgeInset: CGFloat { 16 }

    @ObservedObject var engine: Engine
    let context: PlayerContext
    let isPortrait: Bool
    let speed: Double
    let showsChapters: Bool
    let actions: PlayerControlActions

    var body: some View {
        ZStack {
            scrim.ignoresSafeArea().allowsHitTesting(false)
            Group {
                sideButtons
                VStack(spacing: Space.xs) {
                    topBar
                    Spacer()
                    if showsChapters {
                        PlayerChapterStrip(engine: engine, context: context, onSelect: actions.showChapters)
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
        PlayerTitleRow(item: context.plan.item, onClose: actions.close)
    }

    private var topButtons: some View {
        HStack(spacing: 10) {
            if context.controls.showsDownloadSpeed, let rate = engine.downloadBytesPerSecond {
                Text(TransferRate.shared.label(bytesPerSecond: rate))
                    .textStyle(.caption)
                    .monospacedDigit()
                    .opacity(0.75)
            }
            if context.canCast {
                RoundPlayerButton(icon: .cast, label: "Cast") { actions.openPanel(.cast) }
            }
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
        PlayerTimeline(engine: engine, trickplay: context.trickplay, onInteract: actions.interact)
    }

    private var transport: some View {
        PlayerTransport(
            engine: engine,
            context: context,
            showsSkipButtons: context.controls.showsSkipButtons,
            spacing: isPortrait ? 22 : 18,
            actions: actions
        )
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

}

struct PlayerTitleRow: View {
    private static let logoHeight: CGFloat = 34

    let item: MediaItem
    let onClose: () -> Void

    var body: some View {
        HStack(spacing: Space.s) {
            RoundPlayerButton(icon: .x, label: "Close", extraTouch: Space.l, action: onClose)
            VStack(alignment: .leading, spacing: 2) {
                title
                if let subtitle = item.playerSubtitle {
                    Text(subtitle).textStyle(.secondary).opacity(0.8).lineLimit(1)
                }
            }
            Spacer(minLength: 0)
        }
    }

    @ViewBuilder private var title: some View {
        if let logo = item.logoUrl {
            LogoImage(url: logo, title: item.headline, maxHeight: Self.logoHeight, alignment: .leading, maxWidth: 200, titleStyle: .section, background: .black)
                .frame(height: Self.logoHeight)
        } else {
            Text(item.headline).textStyle(.section).lineLimit(1)
        }
    }
}

struct PlayerTransport<Engine: PlaybackEngine>: View {
    @ObservedObject var engine: Engine
    let context: PlayerContext
    let showsSkipButtons: Bool
    let spacing: CGFloat
    var scale: CGFloat = 1
    let actions: PlayerControlActions

    var body: some View {
        HStack(spacing: spacing) {
            if showsEpisodeButtons, context.previousItem != nil {
                BarPlayerButton(icon: .previous, label: "Previous episode", size: 30 * scale, action: context.actions.playPrevious)
            }
            if showsSkipButtons {
                SkipButton(seconds: skipSeconds, isForward: false, scale: scale) { actions.skip(-skipSeconds) }
            }
            PlayPauseButton(isPlaying: engine.isPlaying, progress: engine.playedFraction, scale: scale) {
                engine.togglePlayback()
                actions.interact()
            }
            if showsSkipButtons {
                SkipButton(seconds: skipSeconds, isForward: true, scale: scale) { actions.skip(skipSeconds) }
            }
            if showsEpisodeButtons, context.nextItem != nil {
                BarPlayerButton(icon: .next, label: "Next episode", size: 30 * scale, action: context.actions.playFollowing)
            }
        }
    }

    private var showsEpisodeButtons: Bool {
        context.controls.showsEpisodeButtons
    }

    private var skipSeconds: Double {
        Double(context.controls.skipSeconds)
    }
}

struct PlayerTimeline<Engine: PlaybackEngine>: View {
    private static var previewLift: CGFloat { 72 }

    @ObservedObject var engine: Engine
    let trickplay: Trickplay?
    let onInteract: () -> Void
    @State private var scrubTime: Double?

    var body: some View {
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

struct PlayerChapterStrip<Engine: PlaybackEngine>: View {
    @ObservedObject var engine: Engine
    let context: PlayerContext
    let onSelect: () -> Void

    var body: some View {
        ChapterStrip(chapters: context.chapters, currentIndex: currentIndex) { chapter in
            engine.seek(to: chapter.startSeconds)
            onSelect()
        }
    }

    private var currentIndex: Int {
        context.chapters.lastIndex { $0.startSeconds <= engine.currentTime } ?? 0
    }
}

private struct SkipButton: View {
    private static var ringSize: CGFloat { 48 }
    private static var numberSize: CGFloat { 13 }

    let seconds: Double
    let isForward: Bool
    let scale: CGFloat
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            RingLabel(text: skipLabel(seconds: seconds, isForward: isForward), size: Self.ringSize * scale, textSize: Self.numberSize * scale)
                .frame(width: (PlayerButtonSize.bar + 4) * scale, height: (PlayerButtonSize.bar + 4) * scale)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(isForward ? "Forward \(Int(seconds)) seconds" : "Back \(Int(seconds)) seconds")
    }
}

func skipLabel(seconds: Double, isForward: Bool) -> String {
    "\(isForward ? "+" : "−")\(Int(seconds))"
}

func playbackTimestamp(_ seconds: Double) -> String {
    let pattern: Duration.TimeFormatStyle.Pattern = seconds >= 3600 ? .hourMinuteSecond : .minuteSecond
    return Duration.seconds(seconds).formatted(.time(pattern: pattern))
}
