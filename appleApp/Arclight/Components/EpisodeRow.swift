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

struct EpisodeCard: View {
    let item: MediaItem
    var isCurrent = false
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: 3) {
            Artwork(imageUrl: item.thumbUrl ?? item.posterUrl, aspectRatio: wideRatio, radius: cardRadius)
                .overlay(alignment: .topTrailing) { if item.userData.played { WatchedTick().padding(Space.s) } }
                .overlay(alignment: .bottom) {
                    if item.isResumable, let progress = item.progressFraction {
                        ProgressBar(fraction: progress.doubleValue).clipShape(.rect(cornerRadius: cardRadius))
                    }
                }
                .overlay { if isCurrent { playMark } }
                .overlay { if isCurrent { RoundedRectangle(cornerRadius: cardRadius).stroke(theme.colors.accent, lineWidth: 2.5) } }
                .padding(.bottom, 8)
            Text(item.numberedTitle)
                .textStyle(.bodyStrong)
                .foregroundStyle(isCurrent ? theme.colors.accent : theme.colors.text)
                .lineLimit(1)
            if let status = item.episodeStatus {
                Text(status).textStyle(.secondary).foregroundStyle(theme.colors.muted).lineLimit(1)
            }
        }
    }

    private var playMark: some View {
        IconImage(.play, size: 18)
            .foregroundStyle(theme.colors.onAccent)
            .frame(width: 52, height: 52)
            .background(theme.colors.accent, in: Circle())
    }
}

private let cardRadius: CGFloat = 20
