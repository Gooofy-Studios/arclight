import ArclightPlayer
import Shared
import SwiftUI

struct CastingControls<Engine: PlaybackEngine>: View {
    private static var transportScale: CGFloat { 1.8 }
    private static var topButtonSize: CGFloat { 46 }
    private static var toolButtonSize: CGFloat { 54 }
    private static var edgeInset: CGFloat { 16 }

    @ObservedObject var engine: Engine
    let context: PlayerContext
    let label: String
    let showsChapters: Bool
    let showsRotate: Bool
    let actions: PlayerControlActions

    var body: some View {
        VStack(spacing: Space.s) {
            topBar
            Spacer(minLength: 0)
            status
            PlayerTransport(
                engine: engine,
                context: context,
                showsSkipButtons: true,
                spacing: Space.xl,
                scale: Self.transportScale,
                actions: actions
            )
            Spacer(minLength: 0)
            PlayerTimeline(engine: engine, trickplay: context.trickplay, onInteract: actions.interact)
            if showsChapters {
                PlayerChapterStrip(engine: engine, context: context, onSelect: actions.showChapters)
            } else {
                tools
            }
        }
        .padding(.horizontal, Self.edgeInset)
        .padding(.vertical, Space.xs)
        .foregroundStyle(.white)
    }

    private var topBar: some View {
        HStack(spacing: Space.s) {
            PlayerTitleRow(item: context.plan.item, onClose: actions.close)
            if showsRotate {
                RoundPlayerButton(icon: .rotate, label: "Rotate to match device", diameter: Self.topButtonSize, action: actions.rotate)
            }
            RoundPlayerButton(icon: .cast, label: "Cast", isActive: true, diameter: Self.topButtonSize) { actions.openPanel(.cast) }
        }
    }

    private var status: some View {
        HStack(spacing: Space.xs) {
            if engine.isLoading {
                ProgressView().tint(.white)
            } else {
                IconImage(.cast, size: 20)
            }
            Text(label).textStyle(.bodyStrong)
        }
        .opacity(0.85)
    }

    private var tools: some View {
        HStack(spacing: Space.xl) {
            if context.chapters.count > 1 {
                toolButton(.chapters, "Chapters", action: actions.showChapters)
            }
            if context.allowsSubtitles, !context.plan.subtitleTracks.isEmpty {
                toolButton(.cc, "Subtitles", isActive: context.subtitles.streamIndex != nil) { actions.openPanel(.subtitles) }
            }
            toolButton(.audio, "Audio") { actions.openPanel(.audio) }
            if context.device == nil {
                toolButton(.hq, "Quality") { actions.openPanel(.quality) }
            }
            toolButton(.info, "Info") { actions.openPanel(.info) }
        }
    }

    private func toolButton(_ icon: ArclightIcon, _ label: String, isActive: Bool = false, action: @escaping () -> Void) -> some View {
        RoundPlayerButton(icon: icon, label: label, isActive: isActive, diameter: Self.toolButtonSize, action: action)
    }
}
