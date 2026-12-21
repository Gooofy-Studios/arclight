import Shared
import SwiftUI

struct PosterStrip: View {
    let items: [MediaItem]
    var row: HomeRow?
    let inset: CGFloat
    let showsMediaBadges: Bool
    var visibleCount: Int?
    var isLandscape = false
    @Environment(\.windowLayout) private var layout

    private var spacing: CGFloat { visibleCount == nil ? Space.s : Space.l }

    private var cardWidth: CGFloat {
        guard let visibleCount, visibleCount > 0 else { return isLandscape ? landscapeCardWidth : 132 }
        let available = layout.size.width - inset * 2 - spacing * CGFloat(visibleCount - 1)
        return max(available / CGFloat(visibleCount), 1)
    }

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            LazyHStack(alignment: .top, spacing: spacing) {
                ForEach(items, id: \.listId) { item in
                    ItemButton(item: item, row: row, route: Route(opening: item)) {
                        PosterCard(
                            title: item.headline,
                            isCollection: item.isCollection,
                            imageUrl: isLandscape ? item.landscapeArtUrl : item.posterUrl,
                            collageUrls: item.collageUrls,
                            subtitle: item.year.map { "\($0)" },
                            aspectRatio: isLandscape ? wideRatio : posterRatio,
                            badge: showsMediaBadges ? item.qualityBadge : nil,
                            isWatched: item.userData.played
                        )
                        .frame(width: cardWidth)
                    }
                }
            }
            .padding(.horizontal, visibleCount == nil ? inset - Space.xxs : inset)
            .padding(.vertical, Space.xs)
        }
    }
}

let landscapeCardWidth: CGFloat = 220
