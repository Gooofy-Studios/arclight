import Shared
import SwiftUI

nonisolated let wideRatio: CGFloat = 16 / 9

struct MediaRow<Trailing: View>: View {
    let title: String
    var subtitle: String?
    let imageUrl: String?
    let imageWidth: CGFloat
    let imageRatio: CGFloat
    var isCard = false
    var imageRadius: CGFloat = 15
    var titleColor: Color?
    var titleMatch: TextMatch?
    @ViewBuilder var trailing: () -> Trailing
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 14) {
            Artwork(imageUrl: imageUrl, aspectRatio: imageRatio, radius: imageRadius).frame(width: imageWidth)
            VStack(alignment: .leading, spacing: 3) {
                HighlightedText(text: title, match: titleMatch, color: titleColor ?? theme.colors.text).textStyle(.bodyStrong).lineLimit(2)
                if let subtitle {
                    Text(subtitle).textStyle(.secondary).foregroundStyle(theme.colors.muted).lineLimit(2)
                }
            }
            Spacer(minLength: 0)
            trailing()
        }
        .padding(isCard ? 9 : 0)
        .background(isCard ? theme.colors.surface : .clear, in: .rect(cornerRadius: Radius.l))
        .overlay { if isCard { RoundedRectangle(cornerRadius: Radius.l).stroke(theme.colors.line) } }
        .contentShape(.rect)
    }
}

extension MediaRow where Trailing == EmptyView {
    init(title: String, subtitle: String?, imageUrl: String?, imageWidth: CGFloat, imageRatio: CGFloat, imageRadius: CGFloat = 15, titleColor: Color? = nil, titleMatch: TextMatch? = nil) {
        self.init(title: title, subtitle: subtitle, imageUrl: imageUrl, imageWidth: imageWidth, imageRatio: imageRatio, imageRadius: imageRadius, titleColor: titleColor, titleMatch: titleMatch) { EmptyView() }
    }
}

struct PlayButton: View {
    var size: CGFloat = Control.iconButton
    var progress: Double?
    var isProminent = false
    let action: () -> Void
    @Environment(\.theme) private var theme

    private let ringWidth: CGFloat = 3

    var body: some View {
        Button(action: action) {
            ZStack {
                if let progress {
                    Circle().stroke(.black.opacity(0.35), lineWidth: ringWidth)
                    Circle()
                        .trim(from: 0, to: progress)
                        .stroke(theme.colors.accent, style: StrokeStyle(lineWidth: ringWidth, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                }
                let inner = progress == nil ? size : size - ringWidth * 4
                IconImage(.play, size: inner * 0.4)
                    .foregroundStyle(isProminent ? theme.colors.onAccent : theme.colors.accent)
                    .frame(width: inner, height: inner)
                    .background(isProminent ? theme.colors.accent : theme.colors.raised, in: Circle())
            }
            .frame(width: size, height: size)
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Play")
    }
}

struct ProgressBar: View {
    let fraction: Double
    @Environment(\.theme) private var theme

    var body: some View {
        GeometryReader { proxy in
            Rectangle().fill(theme.colors.accent).frame(width: proxy.size.width * min(max(fraction, 0), 1), height: 3)
        }
        .frame(height: 3)
    }
}

struct EmptyState: View {
    let icon: ArclightIcon
    let title: String
    let message: String?
    var actionTitle: String?
    var action: () -> Void = {}
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: 0) {
            IconImage(icon, size: 32)
                .foregroundStyle(theme.colors.accent)
                .frame(width: 84, height: 84)
                .background(theme.colors.surface, in: .rect(cornerRadius: Radius.xl))
                .overlay(RoundedRectangle(cornerRadius: Radius.xl).stroke(theme.colors.line))
            Text(title).textStyle(.title).multilineTextAlignment(.center).padding(.top, Space.xl)
            if let message {
                Text(message).textStyle(.body).foregroundStyle(theme.colors.muted).multilineTextAlignment(.center).padding(.top, Space.s)
            }
            if let actionTitle {
                Button(actionTitle, action: action)
                    .buttonStyle(ArclightButtonStyle())
                    .fixedSize()
                    .padding(.top, Space.xl)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.horizontal, Space.xxl)
    }
}
