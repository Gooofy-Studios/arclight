import SwiftUI

struct Overview: View {
    let text: String
    @State private var isExpanded = false
    @State private var fullHeight: CGFloat = 0
    @State private var shownHeight: CGFloat = 0
    @Environment(\.theme) private var theme

    private var isTruncated: Bool { fullHeight > shownHeight + 1 }

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            Text(text)
                .textStyle(.body)
                .lineLimit(isExpanded ? nil : collapsedLines)
                .onGeometryChange(for: CGFloat.self, of: \.size.height) { shownHeight = $0 }
                .background(alignment: .topLeading) { fullText }
            if isExpanded || isTruncated {
                Text(isExpanded ? "Less" : "More")
                    .textStyle(.bodyStrong)
                    .foregroundStyle(theme.colors.accent)
            }
        }
        .contentShape(.rect)
        .onTapGesture { withAnimation(.snappy) { isExpanded.toggle() } }
        .accessibilityAddTraits(.isButton)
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
