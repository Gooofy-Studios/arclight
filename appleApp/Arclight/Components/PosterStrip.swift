import Shared
import SwiftUI

struct PosterStrip: View {
    let items: [MediaItem]
    var row: HomeRow?
    let inset: CGFloat
    let showsMediaBadges: Bool

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            LazyHStack(alignment: .top, spacing: Space.s) {
                ForEach(items, id: \.listId) { item in
                    ItemButton(item: item, row: row, route: Route(opening: item)) {
                        PosterCard(
                            title: item.headline,
                            isCollection: item.isCollection,
                            imageUrl: item.posterUrl,
                            collageUrls: item.collageUrls,
                            subtitle: item.year.map { "\($0)" },
                            badge: showsMediaBadges ? item.qualityBadge : nil,
                            isWatched: item.userData.played
                        )
                        .frame(width: 132)
                    }
                }
            }
            .padding(.horizontal, inset - Space.xxs)
            .padding(.vertical, Space.xs)
        }
    }
}
