import SwiftUI

struct Overview: View {
    let text: String
    @State private var isExpanded = false
    @State private var fullHeight: CGFloat = 0
    @State private var shownHeight: CGFloat = 0
    @Environment(\.theme) private var theme

    private var isTruncated: Bool { fullHeight > shownHeight + 1 }
    private var canToggle: Bool { isExpanded || isTruncated }

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            Text(text)
                .textStyle(.body)
                .lineLimit(isExpanded ? nil : collapsedLines)
                .fixedSize(horizontal: false, vertical: true)
                .onGeometryChange(for: CGFloat.self, of: \.size.height) { shownHeight = $0 }
                .background(alignment: .topLeading) { fullText }
            if canToggle {
                Text(isExpanded ? "Less" : "More")
                    .textStyle(.bodyStrong)
                    .foregroundStyle(theme.colors.accent)
            }
        }
        .contentShape(.rect)
        .onTapGesture {
            guard canToggle else { return }
            withAnimation(.snappy) { isExpanded.toggle() }
        }
        .accessibilityAddTraits(canToggle ? .isButton : [])
    }

    private var fullText: some View {
        Text(text)
            .textStyle(.body)
            .fixedSize(horizontal: false, vertical: true)
            .hidden()
            .onGeometryChange(for: CGFloat.self, of: \.size.height) { fullHeight = $0 }
    }
}

private let collapsedLines = 5
