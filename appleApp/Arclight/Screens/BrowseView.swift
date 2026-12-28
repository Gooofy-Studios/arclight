import Shared
import SwiftUI

typealias BrowseStore = ViewModelStore<BrowseViewModel, BrowseState>

struct BrowseView: View {
    let target: BrowseTarget
    let title: String
    let showsMediaBadges: Bool
    @Environment(\.dismiss) private var dismiss
    @Environment(\.windowLayout) private var layout

    var body: some View {
        WithViewModel(make: { BrowseStore(ArclightShared.shared.browseViewModel(target: target), state: \.state) }) { store in
            ScrollView {
                LargeTitle(text: title, detail: store.state.isFilterable ? nil : store.state.countLabel)
                    .padding(.horizontal, layout.inset)
                    .padding(.bottom, Space.xs)
                BrowseContent(store: store, showsMediaBadges: showsMediaBadges)
            }
            .backBar { dismiss() }
            .filterSheet(store)
        }
        .denScreen()
    }
}

struct BrowseContent: View {
    let store: BrowseStore
    let showsMediaBadges: Bool
    var poster = RowPoster.portrait
    var emptyState: SegmentEmptyState?
    @State private var isNamingCollection = false
    @Environment(\.theme) private var theme
    @Environment(\.windowLayout) private var layout

    private var state: BrowseState { store.state }
    private var gridInset: CGFloat { layout.isTablet ? tabletInset : Space.l }
    private var items: [MediaItem] { state.items }
    private var isEpisodeList: Bool { !items.isEmpty && items.allSatisfy { $0.type == .episode } }
    private var isLandscape: Bool { poster.isLandscape(items: items) }
    private var isCollectionList: Bool { !items.isEmpty && items.allSatisfy { $0.isCollection } }

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            if state.isFilterable {
                LibraryToolbar(state: state, send: send)
                    .padding(.horizontal, gridInset)
            }
            if let error = state.error {
                ErrorCard(message: error.userMessage) { send(BrowseActionRetry.shared) }
                    .padding(.horizontal, Space.xl)
            }
            LazyVGrid(columns: columns, spacing: rowSpacing) {
                Section {
                    ForEach(items, id: \.listId) { item in
                        ItemButton(item: item, route: Route(opening: item)) { cell(item) }
                    }
                } footer: {
                    if state.showsMoreFooter { loadingMore }
                }
            }
            .padding(.horizontal, gridInset)
            .padding(.top, layout.isTablet ? Space.m : Space.xs)
            if state.isAwaitingItems {
                LibraryLoading().padding(.top, LibraryLoading.pageTop)
            }
            if isEmpty {
                emptyView
            }
        }
        .sheet(isPresented: $isNamingCollection) {
            NewCollectionSheet { name in
                isNamingCollection = false
                send(BrowseActionCreateCollection(name: name))
            }
            .presentationDetents([.medium])
        }
    }

    private var isEmpty: Bool {
        items.isEmpty && !state.isLoading && state.error == nil
    }

    @ViewBuilder private var emptyView: some View {
        if !state.filters.isEmpty {
            Text("Nothing here matches these filters.")
                .textStyle(.body)
                .foregroundStyle(theme.colors.muted)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, Space.xl)
        } else if let emptyState {
            EmptyState(
                title: emptyState.title,
                message: emptyState.message,
                actionTitle: emptyState.canCreateCollection ? "New collection" : nil
            ) { isNamingCollection = true }
            .padding(.top, 72)
        }
    }

    private var columns: [GridItem] {
        [GridItem(.adaptive(minimum: minimumColumnWidth), spacing: layout.isTablet ? tabletGridSpacing : 12, alignment: .top)]
    }

    private var rowSpacing: CGFloat {
        if isEpisodeList { Space.s } else if layout.isTablet { tabletRowSpacing } else { Space.xl }
    }

    private var minimumColumnWidth: CGFloat {
        if isEpisodeList { 340 } else if isLandscape { layout.isTablet ? landscapeCardWidth : 150 } else if isCollectionList { layout.isTablet ? 200 : 150 } else { layout.isTablet ? 150 : 104 }
    }

    @ViewBuilder private func cell(_ item: MediaItem) -> some View {
        if isEpisodeList {
            EpisodeRow(item: item)
        } else {
            ItemPosterCard(item: item, showsMediaBadges: showsMediaBadges, isLandscape: isLandscape)
        }
    }

    private var loadingMore: some View {
        LoadingDial()
            .frame(minHeight: 64)
            .task(id: state.loadedCount) { send(BrowseActionLoadMore.shared) }
    }

    private func send(_ action: BrowseAction) {
        store.viewModel.onAction(action: action)
    }
}

struct ItemPosterCard: View {
    let item: MediaItem
    let showsMediaBadges: Bool
    var isLandscape = false

    var body: some View {
        PosterCard(
            title: item.title,
            isCollection: item.isCollection,
            imageUrl: isLandscape ? item.landscapeArtUrl : item.posterUrl,
            collageUrls: item.collageUrls,
            subtitle: item.year.map { "\($0)" },
            aspectRatio: isLandscape ? wideRatio : posterRatio,
            badge: showsMediaBadges ? item.qualityBadge : nil,
            isWatched: item.userData.played
        )
    }
}

let tabletGridSpacing: CGFloat = 20
let tabletRowSpacing: CGFloat = 26

private struct LibraryToolbar: View {
    let state: BrowseState
    let send: (BrowseAction) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: Space.xs) {
            if let count = state.countLabel {
                Text(count).textStyle(.body).foregroundStyle(theme.colors.muted).lineLimit(1)
            }
            Spacer(minLength: Space.xs)
            Button { send(BrowseActionOpenSort.shared) } label: { ToolbarPill(icon: .sort, text: state.sort.field.label) }
                .buttonStyle(.plain)
                .accessibilityLabel("Sort by \(state.sort.field.label), \(state.sort.directionLabel)")
            Button { send(BrowseActionOpenFilters.shared) } label: { ToolbarPill(icon: .hq, text: "Filter", count: Int(state.filters.count)) }
                .buttonStyle(.plain)
        }
        .background {
            GeometryReader { proxy in
                Color.clear.preference(key: ToolbarFrameKey.self, value: proxy.frame(in: .global))
            }
        }
    }
}

private struct ToolbarPill: View {
    let icon: ArclightIcon
    let text: String
    var count = 0
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 6) {
            IconImage(icon, size: 16)
            Text(text).textStyle(.bodyStrong).lineLimit(1)
            if count > 0 {
                Text("\(count)")
                    .textStyle(.caption)
                    .foregroundStyle(theme.colors.onAccent)
                    .frame(minWidth: 19, minHeight: 19)
                    .background(theme.colors.accent, in: Circle())
            }
        }
        .padding(.horizontal, 14)
        .frame(height: 36)
        .background(theme.colors.surface, in: Capsule())
        .overlay(Capsule().stroke(theme.colors.line))
    }
}

extension View {
    func filterSheet(_ store: BrowseStore) -> some View {
        modifier(FilterSheetPresenter(store: store))
    }
}

private struct FilterSheetPresenter: ViewModifier {
    let store: BrowseStore
    @State private var anchor: CGRect?

    func body(content: Content) -> some View {
        content
            .onPreferenceChange(ToolbarFrameKey.self) { anchor = $0 }
            .bottomSheet(item: store.state.sheet, anchor: anchor, onDismiss: { send(BrowseActionCloseFilters.shared) }) { sheet in
                FilterSheetView(sheet: sheet, send: send)
            }
            .bottomSheet(isPresented: Binding(get: { store.state.isSortOpen }, set: { if !$0 { send(BrowseActionCloseSort.shared) } }), anchor: anchor) {
                let options = store.state.sortOptions
                PickerSheet(title: "Sort by", options: options.map(\.pickerOption)) { index in
                    send(BrowseActionSort(field: options[index].sort.field))
                }
            }
    }

    private func send(_ action: BrowseAction) {
        store.viewModel.onAction(action: action)
    }
}

private struct ToolbarFrameKey: PreferenceKey {
    static let defaultValue: CGRect? = nil

    static func reduce(value: inout CGRect?, nextValue: () -> CGRect?) {
        value = nextValue() ?? value
    }
}

private struct FilterSheetView: View {
    let sheet: FilterSheet
    let send: (BrowseAction) -> Void

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Text("Filter").textStyle(.title)
                Spacer()
                CircleButton(icon: .x, label: "Close") { send(BrowseActionCloseFilters.shared) }
            }
            .padding([.horizontal, .top], Space.l)
            FittingScrollView {
                VStack(alignment: .leading, spacing: Space.xl) {
                    FilterGroupsView(groups: sheet.groups) { send(BrowseActionToggleFilter(kind: $0, index: Int32($1))) }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(Space.l)
            }
            HStack(spacing: Space.s) {
                Button("Reset") { send(BrowseActionResetFilters.shared) }
                    .buttonStyle(ArclightButtonStyle(kind: .secondary))
                    .disabled(!sheet.canReset)
                Button(sheet.showLabel) { send(BrowseActionApplyFilters.shared) }
                    .buttonStyle(ArclightButtonStyle())
            }
            .padding(Space.l)
        }
    }
}

private extension SortOption {
    var pickerOption: PickerOption {
        PickerOption(title: label, subtitle: isSelected ? sort.directionLabel : nil, isSelected: isSelected)
    }
}

private struct NewCollectionSheet: View {
    let onCreate: (String) -> Void
    @State private var name = ""

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xl) {
            Text("New collection").textStyle(.title)
            ArclightTextField(label: "Name", text: $name, placeholder: "Name")
            Button("Create") { onCreate(name) }
                .buttonStyle(ArclightButtonStyle())
                .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty)
            Spacer()
        }
        .padding(Space.l)
        .denScreen()
    }
}
