import Shared
import SwiftUI

struct BrowseView: View {
    let sourceId: String
    let parentId: String
    let title: String
    let showsMediaBadges: Bool

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.browseViewModel(sourceId: sourceId, parentId: parentId), state: \.state) }) { store in
            BrowseGrid(store: store, title: title, showsMediaBadges: showsMediaBadges)
        }
        .denScreen()
    }
}

private struct BrowseGrid: View {
    let store: ViewModelStore<BrowseViewModel, BrowseState>
    let title: String
    let showsMediaBadges: Bool
    @Environment(\.dismiss) private var dismiss
    @Environment(\.theme) private var theme

    private var items: [MediaItem] { store.state.items }
    private var isEpisodeList: Bool { !items.isEmpty && items.allSatisfy { $0.type == .episode } }

    var body: some View {
        ScrollView {
            LargeTitle(text: title, detail: countLabel, onBack: { dismiss() })
                .padding(.horizontal, Space.xl)
                .padding(.bottom, Space.xs)
            if let error = store.state.error {
                VStack(alignment: .leading, spacing: Space.s) {
                    Text(error.userMessage).textStyle(.body).foregroundStyle(theme.colors.muted)
                    Button("Try again") { store.viewModel.onAction(action: BrowseActionRetry.shared) }
                        .buttonStyle(ArclightButtonStyle(kind: .secondary))
                }
                .padding(.horizontal, Space.xl)
            }
            LazyVGrid(columns: columns, spacing: isEpisodeList ? Space.s : Space.xl) {
                ForEach(items, id: \.idValue) { item in
                    NavigationLink(value: Route(opening: item)) { cell(item) }
                        .buttonStyle(.plain)
                        .onAppear { loadMoreIfLast(item) }
                }
            }
            .padding(.horizontal, Space.l)
        }
    }

    private var columns: [GridItem] {
        [GridItem(.adaptive(minimum: isEpisodeList ? 340 : 150), spacing: 14, alignment: .top)]
    }

    @ViewBuilder private func cell(_ item: MediaItem) -> some View {
        if isEpisodeList {
            EpisodeRow(item: item)
        } else {
            PosterCard(
                title: item.title,
                imageUrl: item.posterUrl,
                subtitle: item.year.map { "\($0)" },
                badge: showsMediaBadges ? item.qualityBadge : nil,
                isWatched: item.userData.played
            )
        }
    }

    private var countLabel: String? {
        guard let total = store.state.totalCount else { return nil }
        let types = Set(items.map(\.type))
        let (singular, plural) = switch types.count == 1 ? types.first : nil {
        case .movie: ("movie", "movies")
        case .series: ("show", "shows")
        case .season: ("season", "seasons")
        case .episode: ("episode", "episodes")
        default: ("item", "items")
        }
        return "\(total) \(total == 1 ? singular : plural)"
    }

    private func loadMoreIfLast(_ item: MediaItem) {
        if item.idValue == items.last?.idValue {
            store.viewModel.onAction(action: BrowseActionLoadMore.shared)
        }
    }
}

private struct EpisodeRow: View {
    let item: MediaItem
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 14) {
            Artwork(imageUrl: item.posterUrl, aspectRatio: 16 / 9, radius: 15)
                .frame(width: 136)
                .overlay(alignment: .topTrailing) { if item.userData.played { WatchedTick().padding(7) } }
            VStack(alignment: .leading, spacing: 3) {
                Text(item.title).textStyle(.bodyStrong).lineLimit(2)
                if let status {
                    Text(status).textStyle(.secondary).foregroundStyle(theme.colors.muted)
                }
            }
            Spacer(minLength: 0)
        }
        .padding(9)
        .background(theme.colors.surface, in: .rect(cornerRadius: Radius.l))
        .overlay(RoundedRectangle(cornerRadius: Radius.l).stroke(theme.colors.line))
    }

    private var status: String? {
        if item.userData.played { return "Watched" }
        return item.userData.positionSeconds > 0 ? "In progress" : nil
    }
}
