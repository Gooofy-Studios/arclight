import Shared
import SwiftUI

struct PromptOverlay: View {
    let prompt: PlayerPrompt
    let seconds: Double
    let actions: PlayerActions
    let onStop: () -> Void

    var body: some View {
        switch onEnum(of: prompt) {
        case .skip(let skip):
            SkipPromptButton(skip: skip, seconds: seconds, action: actions.skip)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
        case .upNext(let upNext):
            UpNextCard(upNext: upNext, onWatchCredits: actions.dismissUpNext, onPlayNow: actions.playNext)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
        case .stillWatching(let stillWatching):
            PlayerDialog(title: stillWatching.question, detail: stillWatching.detail, isCentered: true) {
                DialogButton(label: "Stop", kind: .secondary, action: onStop)
                DialogButton(label: "Keep watching", kind: .primary, action: actions.playNext)
            }
        }
    }
}

struct PlaybackErrorDialog: View {
    let context: PlayerContext
    let message: String
    let onShowVersions: () -> Void
    let onClose: () -> Void

    var body: some View {
        PlayerDialog(title: title, detail: detail, why: why) {
            if context.plan.versions.count > 1 {
                DialogButton(label: "Other versions", kind: .secondary, action: onShowVersions)
            }
            if let converted {
                DialogButton(label: "Convert and play", kind: .primary) { context.actions.selectQuality(converted) }
            } else {
                DialogButton(label: "Close", kind: .primary, action: onClose)
            }
        }
    }

    private var playsDirectly: Bool {
        !context.stream.isTranscoded
    }

    private var converted: QualityOption? {
        playsDirectly ? context.plan.qualities.first { !$0.isOriginal } : nil
    }

    private var title: String {
        playsDirectly ? "This version can't play directly" : "This version can't play"
    }

    private var detail: String {
        "\(context.plan.item.title), \(context.plan.selectedVersion.label)."
    }

    private var why: String {
        converted == nil ? message : "\(message). Your server can convert it while you watch."
    }
}

struct AwayFromServerDialog: View {
    let onPlay: (_ remindsAgain: Bool) -> Void
    @State private var remindsAgain = true
    @Environment(\.closePlayer) private var closePlayer

    var body: some View {
        PlayerDialog(title: AwayFromServerCopy.shared.TITLE, detail: AwayFromServerCopy.shared.DETAIL, isCentered: true) {
            DialogButton(label: AwayFromServerCopy.shared.CANCEL, kind: .secondary) { closePlayer() }
            DialogButton(label: AwayFromServerCopy.shared.PLAY, kind: .primary) { onPlay(remindsAgain) }
        } option: {
            DialogCheck(label: AwayFromServerCopy.shared.DONT_REMIND, isOn: !remindsAgain) { remindsAgain.toggle() }
        }
    }
}

struct CastInvitationDialog: View {
    let invitation: CastInvitation
    let onAnswer: (_ accepts: Bool) -> Void

    var body: some View {
        PlayerDialog(title: CastInvitationCopy.shared.title(invitation: invitation), detail: CastInvitationCopy.shared.detail(invitation: invitation), isCentered: true) {
            DialogButton(label: CastInvitationCopy.shared.DECLINE, kind: .secondary) { onAnswer(false) }
            DialogButton(label: CastInvitationCopy.shared.ACCEPT, kind: .primary) { onAnswer(true) }
        }
    }
}

struct CastAccountDialog: View {
    let choice: CastAccountChoice
    let onChoose: (CastAccount?) -> Void

    var body: some View {
        PlayerDialog(title: CastAccountCopy.shared.title(choice: choice), detail: CastAccountCopy.shared.detail(choice: choice), isCentered: true) {
            VStack(spacing: 10) {
                DialogButton(label: CastAccountCopy.shared.signIn(choice: choice), kind: .primary) { onChoose(.signIn) }
                DialogButton(label: CastAccountCopy.shared.PLAY_UNSAVED, kind: .secondary) { onChoose(.unsaved) }
                DialogButton(label: CastAccountCopy.shared.CANCEL, kind: .secondary) { onChoose(nil) }
            }
        }
    }
}

private struct DialogCheck: View {
    private static var size: CGFloat { 22 }

    let label: String
    let isOn: Bool
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                RoundedRectangle(cornerRadius: 6)
                    .fill(isOn ? theme.colors.accent : .clear)
                    .strokeBorder(isOn ? theme.colors.accent : theme.colors.muted, lineWidth: 1.5)
                    .frame(width: Self.size, height: Self.size)
                    .overlay { if isOn { IconImage(.check, size: 14).foregroundStyle(theme.colors.onAccent) } }
                Text(label).textStyle(.secondary)
            }
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isOn ? .isSelected : [])
        .padding(.top, Space.xs)
    }
}

private struct PlayerDialog<Buttons: View, Option: View>: View {
    private static var width: CGFloat { 420 }

    let title: String
    let detail: String
    var why: String?
    var isCentered = false
    @ViewBuilder let buttons: () -> Buttons
    @ViewBuilder let option: () -> Option
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: isCentered ? .center : .leading, spacing: Space.xs) {
            Text(title).textStyle(.section)
            Text(detail).textStyle(.secondary).foregroundStyle(theme.colors.muted)
            if let why {
                (Text("Why: ").foregroundStyle(theme.colors.accent).fontWeight(.bold) + Text(why))
                    .textStyle(.secondary)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 11)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(theme.colors.accent.opacity(0.12), in: .rect(cornerRadius: 16))
                    .padding(.top, Space.xs)
            }
            option()
            HStack(spacing: 10) { buttons() }.padding(.top, Space.s)
        }
        .multilineTextAlignment(isCentered ? .center : .leading)
        .foregroundStyle(theme.colors.text)
        .padding(Space.xl)
        .frame(maxWidth: Self.width)
        .panelSurface()
        .padding(Space.m)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(.black.opacity(0.5))
        .ignoresSafeArea()
    }
}

extension PlayerDialog where Option == EmptyView {
    init(title: String, detail: String, why: String? = nil, isCentered: Bool = false, @ViewBuilder buttons: @escaping () -> Buttons) {
        self.init(title: title, detail: detail, why: why, isCentered: isCentered, buttons: buttons, option: { EmptyView() })
    }
}

private struct DialogButton: View {
    let label: String
    let kind: ButtonKind
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            Text(label)
                .textStyle(.button)
                .foregroundStyle(kind == .primary ? theme.colors.onAccent : theme.colors.text)
                .frame(maxWidth: .infinity, minHeight: 48)
                .background(kind == .primary ? theme.colors.accent : theme.colors.raised, in: Capsule())
        }
        .buttonStyle(.plain)
    }
}

private struct SkipPromptButton: View {
    private static var height: CGFloat { 46 }
    private static var ringInset: CGFloat { 6 }

    let skip: PlayerPromptSkip
    let seconds: Double
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                RingLabel(text: secondsLeft, size: Self.height - Self.ringInset * 2, progress: Double(skip.remainingFraction(seconds: seconds)))
                Text(skip.label).textStyle(.button)
            }
            .foregroundStyle(theme.colors.text)
            .padding(.leading, Self.ringInset)
            .padding(.trailing, Space.l)
            .frame(height: Self.height)
            .background(theme.colors.ringFill, in: Capsule())
            .overlay(Capsule().stroke(theme.colors.ringTrack))
        }
        .buttonStyle(.plain)
    }

    private var secondsLeft: String {
        "\(max(Int((skip.targetSeconds - seconds).rounded(.up)), 0))"
    }
}

private struct UpNextCard: View {
    private static var thumbnailWidth: CGFloat { 132 }
    private static var ringSize: CGFloat { 52 }
    private static var width: CGFloat { 330 }

    let upNext: PlayerPromptUpNext
    let onWatchCredits: () -> Void
    let onPlayNow: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .trailing, spacing: Space.s) {
            PromptButton(label: "Watch credits", action: onWatchCredits)
            HStack(spacing: 14) {
                Button(action: onPlayNow) {
                    Artwork(imageUrl: upNext.item.thumbUrl, aspectRatio: 16 / 9, radius: 14)
                        .frame(width: Self.thumbnailWidth)
                        .overlay { RingPlay(size: Self.ringSize, progress: Double(upNext.countdownFraction)) }
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Play now")
                VStack(alignment: .leading, spacing: 2) {
                    Text(upNext.countdownLabel.uppercased()).textStyle(.caption).fontWeight(.semibold).tracking(1.2).foregroundStyle(theme.colors.accent)
                    Text(upNext.item.numberedTitle).textStyle(.bodyStrong).lineLimit(1)
                    if let detail = upNext.item.upNextLabel {
                        Text(detail).textStyle(.caption).foregroundStyle(theme.colors.muted).lineLimit(1)
                    }
                }
                Spacer(minLength: 0)
            }
            .foregroundStyle(theme.colors.text)
            .padding(Space.s)
            .frame(width: Self.width)
            .panelSurface()
        }
    }
}

private struct PromptButton: View {
    let label: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(label)
                .textStyle(.button)
                .foregroundStyle(.white)
                .padding(.horizontal, Space.l)
                .frame(height: 44)
                .background(.white.opacity(0.16), in: Capsule())
        }
        .buttonStyle(.plain)
    }
}
