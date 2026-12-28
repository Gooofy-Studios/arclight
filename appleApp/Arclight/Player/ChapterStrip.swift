import Shared
import SwiftUI

struct ChapterStrip: View {
    private static var cardWidth: CGFloat { 132 }

    let chapters: [Chapter]
    let currentIndex: Int
    let onSelect: (Chapter) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(alignment: .top, spacing: Space.s) {
                    ForEach(Array(chapters.enumerated()), id: \.offset) { index, chapter in
                        Button { onSelect(chapter) } label: {
                            card(chapter, number: index + 1, isCurrent: index == currentIndex)
                        }
                        .buttonStyle(.plain)
                        .id(index)
                    }
                }
                .padding(.vertical, Space.xxs)
            }
            .scrollClipDisabled()
            .onAppear { proxy.scrollTo(currentIndex, anchor: .center) }
        }
    }

    private func card(_ chapter: Chapter, number: Int, isCurrent: Bool) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Artwork(imageUrl: chapter.imageUrl, aspectRatio: 16 / 9, radius: Radius.s, labelsMissing: false)
                .overlay(RoundedRectangle(cornerRadius: Radius.s).stroke(isCurrent ? theme.colors.accent : .clear, lineWidth: 2))
            Text(chapter.name ?? "Chapter \(number)")
                .textStyle(.caption)
                .foregroundStyle(isCurrent ? theme.colors.accent : .white)
                .lineLimit(1)
            Text(playbackTimestamp(chapter.startSeconds))
                .textStyle(.caption)
                .foregroundStyle(.white.opacity(0.6))
                .monospacedDigit()
        }
        .frame(width: Self.cardWidth)
        .accessibilityElement(children: .combine)
    }
}
