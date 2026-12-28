import Shared
import SwiftUI

struct LibraryView: View {
    let showsMediaBadges: Bool

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.libraryTabViewModel(), state: \.state) }) { store in
            LibraryContent(store: store, showsMediaBadges: showsMediaBadges)
        }
        .denScreen(showsAmbient: true)
    }
}

nonisolated private let pagerSpace = "pager"

private struct LibraryContent: View {
    let store: ViewModelStore<LibraryTabViewModel, LibraryTabState>
    @State private var hasAppeared = false
    let showsMediaBadges: Bool
    @State private var showsMore = false
    @Environment(\.navigate) private var navigate
    @State private var page: Int?
    @State private var pagerPosition: CGFloat?
    @Environment(\.windowLayout) private var layout

    private var state: LibraryTabState { store.state }
    private var currentPage: Int { page ?? Int(state.selected) }
    private var segmentsInHeader: Bool { layout.tier >= .medium }

    var body: some View {
        VStack(alignment: .leading, spacing: Space.l) {
            HStack(spacing: Space.s) {
                LargeTitle(text: "Library").fixedSize()
                Spacer(minLength: 0)
                if segmentsInHeader, state.segments.count > 1 {
                    segments.fixedSize()
                }
                if let menu = state.serverMenu { serverMenu(menu) }
                if state.segment != nil { posterMenu }
                if state.hasFavorites {
                    CircleButton(icon: .heart, label: "Favorites") { navigate(.favorites) }
                }
            }
            .padding(.horizontal, layout.inset)
            if !segmentsInHeader, state.segments.count > 1 {
                segments.padding(.horizontal, layout.isTablet ? tabletInset : Space.l)
            }
            if state.segments.isEmpty {
                if state.isLoading {
                    LibraryLoading().frame(maxHeight: .infinity)
                } else {
                    Spacer()
                }
            } else if state.isMoreSelected {
                segmentPage(Int(state.selected)).fadesUnderSegments().transition(.move(edge: .trailing))
            } else {
                pager.fadesUnderSegments().transition(.move(edge: .leading))
            }
        }
        .clippedHorizontally()
        .animation(.snappy, value: state.isMoreSelected)
        .padding(.top, Space.xs)
        .onAppear {
            page = Int(state.selected)
            if hasAppeared { store.viewModel.onAction(action: LibraryTabActionRefresh.shared) }
            hasAppeared = true
        }
        .onChange(of: layout.isTablet, initial: true) { _, isWide in
            store.viewModel.onAction(action: LibraryTabActionChangeWidth(isWide: isWide))
        }
        .onChange(of: state.selected) { _, selected in page = Int(selected) }
        .onChange(of: page) { _, index in
            if let index, pages.contains(index), index != Int(state.selected) { select(index) }
        }
    }

    @ViewBuilder private func serverMenu(_ menu: HomeServerMenu) -> some View {
        let choose = { store.viewModel.onAction(action: LibraryTabActionChooseServer(sourceId: $0)) }
        if layout.isTablet {
            HomeServerButton(menu: menu, onChoose: choose)
        } else {
            CircleMenu(icon: .server, label: "Server: \(menu.label)", isActive: menu.chosen != nil) {
                ForEach(menu.options, id: \.self) { option in
                    CheckedMenuButton(title: option.name, isSelected: option.sourceId == menu.chosen) { choose(option.sourceId) }
                }
            }
        }
    }

    private var posterMenu: some View {
        CircleMenu(icon: .layout, label: "Posters: \(state.poster.label)", isActive: state.poster != .auto) {
            ForEach(state.posterOptions, id: \.self) { poster in
                CheckedMenuButton(title: poster.label, isSelected: poster == state.poster) {
                    store.viewModel.onAction(action: LibraryTabActionSetPoster(poster: poster))
                }
            }
        }
    }

    private var pager: some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal) {
                HStack(spacing: 0) {
                    ForEach(pages, id: \.self) { index in
                        segmentPage(index)
                            .safeAreaPadding(.leading, layout.safeArea.leading)
                            .safeAreaPadding(.trailing, layout.safeArea.trailing)
                            .containerRelativeFrame(.horizontal)
                            .id(index)
                    }
                }
                .scrollTargetLayout()
                .onGeometryChange(for: CGRect.self, of: { $0.frame(in: .named(pagerSpace)) }, action: trackPosition)
            }
            .coordinateSpace(.named(pagerSpace))
            .scrollTargetBehavior(.paging)
            .scrollIndicators(.hidden)
            .scrollPosition(id: $page)
            .ignoresSafeArea(.container, edges: .horizontal)
            .onAppear { proxy.scrollTo(currentPage) }
        }
    }

    @ViewBuilder
    private func segmentPage(_ index: Int) -> some View {
        if state.segments.indices.contains(index) {
            let segment = state.segments[index]
            ScrollView {
                SegmentContent(segment: segment, poster: state.poster(segment: segment), showsMediaBadges: showsMediaBadges)
                    .padding(.top, segmentsFade)
                    .padding(.bottom, Space.xl)
            }
            .scrollsToTopOnTabReselect()
        }
    }

    private func trackPosition(_ content: CGRect) {
        guard !pages.isEmpty, content.width > 0 else { return }
        pagerPosition = -content.minX / (content.width / CGFloat(pages.count))
    }

    private var pages: [Int] {
        state.pinned.map { Int($0.index) }
    }

    private var segments: some View {
        var options = state.pinned.map { (value: Int($0.index), label: $0.segment.title) }
        if !state.more.isEmpty {
            options.append((value: moreValue, label: state.moreLabel))
        }
        return SegmentedControl(options: options, selection: selection, fillsWidth: !segmentsInHeader, position: state.isMoreSelected ? nil : pagerPosition)
            .bottomSheet(isPresented: $showsMore) {
                PickerSheet(title: "More libraries", options: state.more.map(pickerOption)) { select(Int(state.more[$0].index)) }
            }
    }

    private var selection: Binding<Int> {
        Binding(
            get: { state.isMoreSelected ? moreValue : currentPage },
            set: { $0 == moreValue ? (showsMore = true) : select($0) }
        )
    }

    private func select(_ index: Int) {
        showsMore = false
        page = index
        store.viewModel.onAction(action: LibraryTabActionSelect(index: Int32(index)))
    }

    private func pickerOption(_ option: SegmentOption) -> PickerOption {
        PickerOption(
            title: option.segment.title,
            icon: option.segment.emptyState.canCreateCollection ? .layout : .lib,
            isSelected: option.index == state.selected
        )
    }

    private let moreValue = -1
}

private struct SegmentContent: View {
    let segment: LibrarySegment
    let poster: RowPoster
    let showsMediaBadges: Bool

    var body: some View {
        WithViewModel(make: { BrowseStore(ArclightShared.shared.browseViewModel(target: segment.target), state: \.state) }) { store in
            BrowseContent(store: store, showsMediaBadges: showsMediaBadges, poster: poster, emptyState: segment.emptyState)
                .filterSheet(store)
        }
        .id(segment.target)
    }
}

private extension View {
    func fadesUnderSegments() -> some View {
        fadesTopEdge().padding(.top, -segmentsFade)
    }

    func clippedHorizontally() -> some View {
        mask { Rectangle().padding(.vertical, -verticalOverflow).ignoresSafeArea() }
    }
}

private let segmentsFade = Space.s
private let verticalOverflow: CGFloat = 400
