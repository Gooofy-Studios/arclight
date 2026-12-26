import SwiftUI

struct LogoImage: View {
    let url: String
    let title: String
    let maxHeight: CGFloat
    var alignment: Alignment = .center
    var maxWidth = logoMaxWidth
    var titleStyle = TextToken.largeTitle
    var background: Color?
    @Environment(\.theme) private var theme
    @State private var image: UIImage?
    @State private var showsTitle = false

    var body: some View {
        Group {
            if let image = LogoContrastStore.cached(url, on: backgroundColor) ?? image {
                Image(uiImage: image).resizable().scaledToFit()
            } else {
                Color.clear.overlay(alignment: alignment) { if showsTitle { titleText } }
            }
        }
        .frame(maxWidth: maxWidth, maxHeight: maxHeight, alignment: alignment)
        .task(id: [url, backgroundColor] as [AnyHashable]) { await load() }
        .task(id: url) { await showTitleIfSlow() }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(title)
        .accessibilityAddTraits(.isHeader)
    }

    private var backgroundColor: UIColor { UIColor(background ?? theme.colors.bg) }

    private func load() async {
        guard let logo = await ImageStore.shared.image(url, maxPixelSize: logoPixelSize) else { return }
        let readable = await LogoContrastStore.readable(logo, url: url, on: backgroundColor)
        guard !Task.isCancelled else { return }
        image = readable
    }

    private var titleText: some View {
        Text(title)
            .textStyle(titleStyle)
            .lineLimit(2)
            .minimumScaleFactor(0.5)
            .multilineTextAlignment(alignment == .center ? .center : .leading)
            .transition(.opacity)
    }

    private func showTitleIfSlow() async {
        showsTitle = false
        guard (try? await Task.sleep(for: logoGracePeriod)) != nil else { return }
        withAnimation(.easeOut(duration: 0.2)) { showsTitle = true }
    }
}

nonisolated private let logoMaxWidth: CGFloat = 300
nonisolated private let logoPixelSize = 900
nonisolated private let logoGracePeriod = Duration.milliseconds(400)
