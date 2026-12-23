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
    var zoomRoute: Route?
    @ViewBuilder var trailing: () -> Trailing
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 14) {
            Artwork(imageUrl: imageUrl, aspectRatio: imageRatio, radius: imageRadius).frame(width: imageWidth).titleZoomSource(zoomRoute)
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
    init(title: String, subtitle: String?, imageUrl: String?, imageWidth: CGFloat, imageRatio: CGFloat, imageRadius: CGFloat = 15, titleColor: Color? = nil, titleMatch: TextMatch? = nil, zoomRoute: Route? = nil) {
        self.init(title: title, subtitle: subtitle, imageUrl: imageUrl, imageWidth: imageWidth, imageRatio: imageRatio, imageRadius: imageRadius, titleColor: titleColor, titleMatch: titleMatch, zoomRoute: zoomRoute) { EmptyView() }
    }
}

struct EmptyState: View {
    let title: String
    let message: String?
    var actionTitle: String?
    var action: () -> Void = {}
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: 0) {
            StatePanel {
                Text(title).textStyle(.title).multilineTextAlignment(.center)
            }
            if let message {
                Text(message).textStyle(.body).foregroundStyle(theme.colors.muted).multilineTextAlignment(.center).padding(.top, Space.l)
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
