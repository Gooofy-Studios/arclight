import SwiftUI

struct ScrollExtent: Equatable {
    var offset: CGFloat = 0
    var content: CGFloat = 0
    var visible: CGFloat = 0

    var isScrollable: Bool { content > visible + 1 }
    fileprivate var visibleFraction: CGFloat { visible / content }
    fileprivate var progress: CGFloat { offset / (content - visible) }
}

extension View {
    func measuringScrollContent(_ extent: Binding<ScrollExtent>, leadingMargin: CGFloat = 0) -> some View {
        onGeometryChange(for: CGRect.self, of: { $0.frame(in: .scrollView) }) { frame in
            extent.wrappedValue.offset = leadingMargin - frame.minX
            extent.wrappedValue.content = frame.width
        }
    }

    func measuringScrollView(_ extent: Binding<ScrollExtent>, margins: CGFloat = 0) -> some View {
        onGeometryChange(for: CGFloat.self, of: \.size.width) { extent.wrappedValue.visible = $0 - margins }
    }
}

struct ScrollBar: View {
    let extent: ScrollExtent
    @Environment(\.theme) private var theme

    var body: some View {
        if extent.isScrollable {
            Capsule()
                .fill(theme.colors.line)
                .frame(width: trackWidth, height: barHeight)
                .overlay(alignment: .leading) {
                    Capsule()
                        .fill(theme.colors.accent)
                        .frame(width: thumbWidth)
                        .offset(x: (trackWidth - thumbWidth) * min(max(extent.progress, 0), 1))
                }
                .accessibilityHidden(true)
        }
    }

    private var thumbWidth: CGFloat { max(trackWidth * min(extent.visibleFraction, 1), barHeight * 3) }
}

private let trackWidth: CGFloat = 96
private let barHeight: CGFloat = 4
