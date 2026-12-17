import Shared
import SwiftUI

struct EpisodeRow: View {
    let item: MediaItem
    var isCurrent = false
    private let title: String
    private let detail: String?
    @Environment(\.theme) private var theme

    init(item: MediaItem, isCurrent: Bool = false, title: String? = nil, detail: String? = nil) {
        self.item = item
        self.isCurrent = isCurrent
        self.title = title ?? item.numberedTitle
        self.detail = detail ?? item.episodeStatus
    }

    var body: some View {
        HStack(spacing: 14) {
            Artwork(imageUrl: item.thumbUrl ?? item.posterUrl, aspectRatio: 16 / 9, radius: 15)
                .frame(width: 136)
                .overlay(alignment: .topTrailing) { if item.userData.played { WatchedTick().padding(7) } }
                .overlay(alignment: .bottom) {
                    if item.isResumable, let progress = item.progressFraction {
                        ProgressBar(fraction: progress.doubleValue).clipShape(.rect(cornerRadius: 15))
                    }
                }
            VStack(alignment: .leading, spacing: 3) {
                Text(title).textStyle(.bodyStrong).foregroundStyle(isCurrent ? theme.colors.accent : theme.colors.text).lineLimit(2)
                if let detail {
                    Text(detail).textStyle(.secondary).foregroundStyle(theme.colors.muted)
                }
                if let score = item.communityRatingLabel {
                    HStack(spacing: 6) {
                        ImdbMark()
                        Text(score).textStyle(.secondary).foregroundStyle(theme.colors.muted)
                    }
                    .padding(.top, 3)
                    .accessibilityElement(children: .combine)
                    .accessibilityLabel("IMDb \(score)")
                }
            }
            Spacer(minLength: 0)
        }
        .padding(9)
        .background(theme.colors.surface, in: .rect(cornerRadius: Radius.l))
        .overlay(RoundedRectangle(cornerRadius: Radius.l).stroke(isCurrent ? theme.colors.accent : theme.colors.line, lineWidth: isCurrent ? 1.5 : 1))
    }
}
