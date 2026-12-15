import Shared
import SwiftUI

struct BrowseView: View {
    let target: BrowseTarget
    let title: String
    let showsMediaBadges: Bool

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.browseViewModel(target: target), state: \.state) }) { store in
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
            if !store.state.modes.isEmpty {
                FilterChips(options: store.state.modes.map { (value: $0, label: $0 == .titles ? title : "Collections") }, selection: modeBinding)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, Space.l)
                    .padding(.bottom, Space.xs)
            }
            if store.state.isFilterable {
                LibraryFilterBar(store: store).padding(.bottom, Space.s)
            }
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
            if store.state.items.isEmpty && !store.state.isLoading && !store.state.filters.isEmpty {
                Text("Nothing here matches these filters.")
                    .textStyle(.body)
                    .foregroundStyle(theme.colors.muted)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, Space.xl)
            }
        }
    }

    private var modeBinding: Binding<BrowseMode> {
        Binding(get: { store.state.mode }, set: { store.viewModel.onAction(action: BrowseActionSelectMode(mode: $0)) })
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
                collageUrls: item.collageUrls,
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
        case .collection: ("collection", "collections")
        case .playlist: ("playlist", "playlists")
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

private struct LibraryFilterBar: View {
    let store: ViewModelStore<BrowseViewModel, BrowseState>

    private var state: BrowseState { store.state }

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: Space.xs) {
                sortMenu
                ForEach(state.filterChips, id: \.kind) { chip in
                    filterMenu(chip)
                }
                if !state.filters.isEmpty {
                    Button { send(BrowseActionClearFilters.shared) } label: {
                        FilterChipLabel(text: "Clear", isSelected: false, icon: .x)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, Space.l)
        }
    }

    private var sortMenu: some View {
        Menu {
            Section {
                ForEach(state.sortFields, id: \.self) { field in
                    option(field.label, isSelected: field == state.sort.field) { selectSort(ItemSort(field: field, descending: field.startsDescending)) }
                }
            }
            Section {
                ForEach(state.sortDirections, id: \.self) { sort in
                    option(sort.directionLabel, isSelected: sort == state.sort) { selectSort(sort) }
                }
            }
        } label: {
            FilterChipLabel(text: state.sort.field.label, isSelected: false, icon: .sort, showsChevron: true)
        }
        .menuActionDismissBehavior(.disabled)
    }

    private func filterMenu(_ chip: FilterChip) -> some View {
        Menu {
            option("Any", isSelected: !chip.isActive) { select(chip, nil) }
            ForEach(Array(chip.options.enumerated()), id: \.offset) { index, label in
                option(label, isSelected: chip.selectedIndex?.intValue == index) { select(chip, index) }
            }
        } label: {
            FilterChipLabel(text: chip.label, isSelected: chip.isActive, showsChevron: true)
        }
    }

    private func option(_ title: String, isSelected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            if isSelected {
                Label(title, systemImage: "checkmark")
            } else {
                Text(title)
            }
        }
    }

    private func selectSort(_ sort: ItemSort) {
        send(BrowseActionSelectSort(sort: sort))
    }

    private func select(_ chip: FilterChip, _ index: Int?) {
        send(BrowseActionSelectFilter(kind: chip.kind, index: index.map { KotlinInt(value: Int32($0)) }))
    }

    private func send(_ action: BrowseAction) {
        store.viewModel.onAction(action: action)
    }
}
