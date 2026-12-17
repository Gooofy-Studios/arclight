import Shared
import SwiftUI

typealias BrowseStore = ViewModelStore<BrowseViewModel, BrowseState>

struct BrowseView: View {
    let target: BrowseTarget
    let title: String
    let showsMediaBadges: Bool
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        WithViewModel(make: { BrowseStore(ArclightShared.shared.browseViewModel(target: target), state: \.state) }) { store in
            ScrollView {
                LargeTitle(text: title, detail: store.state.isFilterable ? nil : store.state.countLabel, onBack: { dismiss() })
                    .padding(.horizontal, Space.xl)
                    .padding(.bottom, Space.xs)
                BrowseContent(store: store, showsMediaBadges: showsMediaBadges)
            }
            .filterSheet(store)
        }
        .denScreen()
    }
}

struct BrowseContent: View {
    let store: BrowseStore
    let showsMediaBadges: Bool
    var emptyState: SegmentEmptyState?
    @State private var isNamingCollection = false
    @Environment(\.theme) private var theme

    private var state: BrowseState { store.state }
    private var items: [MediaItem] { state.items }
    private var isEpisodeList: Bool { !items.isEmpty && items.allSatisfy { $0.type == .episode } }
    private var isCollectionList: Bool { !items.isEmpty && items.allSatisfy { $0.isCollection } }

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            if state.isFilterable {
                LibraryToolbar(state: state, send: send)
                    .padding(.horizontal, Space.l)
            }
            if let error = state.error {
                VStack(alignment: .leading, spacing: Space.s) {
                    Text(error.userMessage).textStyle(.body).foregroundStyle(theme.colors.muted)
                    Button("Try again") { send(BrowseActionRetry.shared) }
                        .buttonStyle(ArclightButtonStyle(kind: .secondary))
                }
                .padding(.horizontal, Space.xl)
            }
            LazyVGrid(columns: columns, spacing: isEpisodeList ? Space.s : Space.xl) {
                ForEach(items, id: \.listId) { item in
                    ItemButton(item: item, route: Route(opening: item)) { cell(item) }
                        .onAppear { loadMoreIfLast(item) }
                }
            }
            .padding(.horizontal, Space.l)
            .padding(.top, Space.xs)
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
                icon: emptyState.canCreateCollection ? .layout : .lib,
                title: emptyState.title,
                message: emptyState.message,
                actionTitle: emptyState.canCreateCollection ? "New collection" : nil
            ) { isNamingCollection = true }
            .padding(.top, 72)
        }
    }

    private var columns: [GridItem] {
        [GridItem(.adaptive(minimum: minimumColumnWidth), spacing: 12, alignment: .top)]
    }

    private var minimumColumnWidth: CGFloat {
        if isEpisodeList { 340 } else if isCollectionList { 150 } else { 104 }
    }

    @ViewBuilder private func cell(_ item: MediaItem) -> some View {
        if isEpisodeList {
            EpisodeRow(item: item)
        } else {
            PosterCard(
                title: item.title,
                isCollection: item.isCollection,
                imageUrl: item.posterUrl,
                collageUrls: item.collageUrls,
                subtitle: item.year.map { "\($0)" },
                badge: showsMediaBadges ? item.qualityBadge : nil,
                isWatched: item.userData.played
            )
        }
    }

    private func loadMoreIfLast(_ item: MediaItem) {
        if item.listId == items.last?.listId {
            send(BrowseActionLoadMore.shared)
        }
    }

    private func send(_ action: BrowseAction) {
        store.viewModel.onAction(action: action)
    }
}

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
        sheet(isPresented: Binding(get: { store.state.sheet != nil }, set: { if !$0 { store.viewModel.onAction(action: BrowseActionCloseFilters.shared) } })) {
            if let sheet = store.state.sheet {
                FilterSheetView(sheet: sheet) { store.viewModel.onAction(action: $0) }
                    .presentationDetents([.large])
            }
        }
        .sheet(isPresented: Binding(get: { store.state.isSortOpen }, set: { if !$0 { store.viewModel.onAction(action: BrowseActionCloseSort.shared) } })) {
            let options = store.state.sortOptions
            PickerSheet(title: "Sort by", options: options.map(\.pickerOption)) { index in
                store.viewModel.onAction(action: BrowseActionSort(field: options[index].sort.field))
            }
        }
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
            ScrollView {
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
        .denScreen()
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
