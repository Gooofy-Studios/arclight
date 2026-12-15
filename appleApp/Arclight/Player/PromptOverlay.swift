import Shared
import SwiftUI

struct PromptOverlay: View {
    let prompt: PlayerPrompt
    let actions: PlayerActions
    let onStop: () -> Void

    var body: some View {
        switch onEnum(of: prompt) {
        case .skip(let skip):
            SkipButton(label: skip.label, action: actions.skip)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
        case .upNext(let upNext):
            UpNextCard(upNext: upNext, onWatchCredits: actions.dismissUpNext, onPlayNow: actions.playNext)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
        case .stillWatching(let stillWatching):
            StillWatchingDialog(prompt: stillWatching, onStop: onStop, onKeepWatching: actions.playNext)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(.black.opacity(0.6))
                .ignoresSafeArea()
        }
    }
}

private struct SkipButton: View {
    let label: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: Space.xs) {
                IconImage(.skip, size: 16)
                Text(label).textStyle(.bodyStrong)
            }
            .foregroundStyle(.black)
            .padding(.horizontal, Space.m)
            .frame(height: 40)
            .background(.white, in: Capsule())
            .shadow(color: .black.opacity(0.4), radius: 10, y: 6)
        }
        .buttonStyle(.plain)
    }
}

private struct UpNextCard: View {
    private static var thumbnailWidth: CGFloat { 104 }

    let upNext: PlayerPromptUpNext
    let onWatchCredits: () -> Void
    let onPlayNow: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .trailing, spacing: Space.xs) {
            HStack(spacing: Space.xs) {
                PromptButton(label: "Watch credits", kind: .secondary, action: onWatchCredits)
                PromptButton(label: "Play now", icon: .play, kind: .primary, action: onPlayNow)
            }
            HStack(spacing: Space.s) {
                Artwork(imageUrl: upNext.episode.thumbUrl, aspectRatio: 16 / 9, radius: Radius.s)
                    .frame(width: Self.thumbnailWidth)
                VStack(alignment: .leading, spacing: 2) {
                    Text(upNext.countdownLabel).textStyle(.caption).foregroundStyle(theme.colors.accent)
                    Text(upNext.episode.numberedTitle).textStyle(.bodyStrong).lineLimit(1)
                    if let detail = upNext.episode.upNextLabel {
                        Text(detail).textStyle(.caption).foregroundStyle(.white.opacity(0.7)).lineLimit(1)
                    }
                }
            }
            .padding(Space.xs)
            .padding(.trailing, Space.s)
            .background(theme.colors.glass, in: .rect(cornerRadius: Radius.m))
        }
        .foregroundStyle(.white)
    }
}

private struct StillWatchingDialog: View {
    private static var width: CGFloat { 320 }

    let prompt: PlayerPromptStillWatching
    let onStop: () -> Void
    let onKeepWatching: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: Space.s) {
            Text(prompt.question).textStyle(.section).multilineTextAlignment(.center)
            Text(prompt.detail).textStyle(.secondary).foregroundStyle(theme.colors.muted).multilineTextAlignment(.center)
            HStack(spacing: Space.xs) {
                Button("Stop", action: onStop).buttonStyle(ArclightButtonStyle(kind: .secondary))
                Button("Keep watching", action: onKeepWatching).buttonStyle(ArclightButtonStyle())
            }
            .padding(.top, Space.xs)
        }
        .foregroundStyle(theme.colors.text)
        .padding(Space.xl)
        .frame(width: Self.width)
        .background(theme.colors.surface, in: .rect(cornerRadius: Radius.xl))
        .overlay(RoundedRectangle(cornerRadius: Radius.xl).stroke(theme.colors.line))
    }
}

private struct PromptButton: View {
    let label: String
    var icon: ArclightIcon?
    let kind: ButtonKind
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                if let icon { IconImage(icon, size: 14) }
                Text(label).textStyle(.bodyStrong)
            }
            .foregroundStyle(kind == .primary ? theme.colors.onAccent : .white)
            .padding(.horizontal, Space.m)
            .frame(height: 38)
            .background(kind == .primary ? AnyShapeStyle(theme.colors.accent) : AnyShapeStyle(theme.colors.glass), in: Capsule())
        }
        .buttonStyle(.plain)
    }
}
