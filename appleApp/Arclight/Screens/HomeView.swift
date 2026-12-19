import Shared
import SwiftUI

struct HomeView: View {
    let isWide: Bool
    let showsMediaBadges: Bool
    let profile: ProfileTile?
    let isPro: Bool
    let onProfiles: () -> Void
    let onNeedsServer: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.homeViewModel(), state: \.state) }) { store in
            HomeContent(store: store, isWide: isWide, showsMediaBadges: showsMediaBadges, profile: profile, isPro: isPro, onProfiles: onProfiles, onNeedsServer: onNeedsServer)
        }
        .denScreen()
    }
}

private struct HomeContent: View {
    let store: ViewModelStore<HomeViewModel, HomeState>
    let isWide: Bool
    let showsMediaBadges: Bool
    let profile: ProfileTile?
    let isPro: Bool
    let onProfiles: () -> Void
    let onNeedsServer: () -> Void
    @State private var hasAppeared = false
    @Environment(\.theme) private var theme
    @Environment(\.navigate) private var navigate
    @Environment(\.openPaywall) private var openPaywall

    private var inset: CGFloat { isWide ? 40 : Space.xl }
    private var state: HomeState { store.state }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xxl) {
                VStack(alignment: .leading, spacing: Space.l) {
                    HStack {
                        Wordmark()
                        Spacer()
                        if let profile {
                            Button(action: onProfiles) { ProfileFace(initial: profile.initial, avatar: profile.avatar, size: 38) }
                                .buttonStyle(.plain)
                                .accessibilityLabel("Switch profile")
                        }
                    }
                    greeting
                }
                .padding(.horizontal, inset)
                ForEach(Array(state.sections.enumerated()), id: \.offset) { _, section in
                    sectionView(section)
                }
                editHomeButton.padding(.horizontal, inset - Space.xxs)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, Space.xs)
            .padding(.bottom, Space.xl)
        }
        .refreshable { refresh() }
        .overlay(alignment: .bottom) {
            if let notice = state.unreachableNotice {
                Toast(icon: .wifiOff, text: notice, actionLabel: "Retry", action: refresh)
                    .padding(.bottom, Space.xs)
            }
        }
        .animation(.snappy, value: state.unreachableNotice)
        .onAppear {
            if hasAppeared { refresh() }
            hasAppeared = true
            if !state.hasServers { onNeedsServer() }
        }
        .onChange(of: state.hasServers) { _, hasServers in if !hasServers { onNeedsServer() } }
    }

    @ViewBuilder private func sectionView(_ section: HomeSection) -> some View {
        switch onEnum(of: section) {
        case .continueWatching(let section):
            ContinueWatching(items: section.items, row: section.row, isWide: isWide, margin: inset - Space.xxs)
        case .items(let section):
            ItemsRow(section: section, inset: inset, showsMediaBadges: showsMediaBadges)
        }
    }

    private var editHomeButton: some View {
        Button { isPro ? navigate(.homeLayout) : openPaywall() } label: {
            ListCard { ListRow("Edit home screen", icon: .layout, subtitle: "Reorder, hide or add rows") }
        }
        .buttonStyle(.plain)
    }

    private func refresh() {
        store.viewModel.onAction(action: HomeActionRefresh.shared)
    }

    private var greeting: some View {
        VStack(alignment: .leading, spacing: 7) {
            Text(HomeGreeting.shared.forHour(hour: Int32(Calendar.current.component(.hour, from: .now))))
                .textStyle(.largeTitle)
            if let summary {
                Text(summary).textStyle(.body).foregroundStyle(theme.colors.muted)
            }
        }
    }

    private var summary: String? {
        switch state.servers.count {
        case 0: nil
        case 1: "Your libraries are ready."
        default: "Your libraries from \(state.servers.count) servers."
        }
    }
}

private struct ContinueWatching: View {
    let items: [MediaItem]
    let row: HomeRow
    let isWide: Bool
    let margin: CGFloat
    @State private var stripExtent = ScrollExtent()
    @Environment(\.windowLayout) private var layout

    private var visibleColumns: Int { isWide ? layout.fitColumns(minWidth: 220, spacing: resumeSpacing) : 2 }
    private var cards: [MediaItem] { Array(items.dropFirst()) }
    private var rows: Int { isWide || cards.count > visibleColumns ? 2 : 1 }
    private var pages: [[MediaItem]] { chunks(cards) }

    private var gridWidth: CGFloat { layout.size.width - margin * 2 }

    private var gridCell: CGFloat {
        let columns = CGFloat(visibleColumns)
        let posterWidthPerCell = posterRatio * 2 / wideRatio
        return (gridWidth - posterRatio * resumeSpacing - columns * resumeSpacing) / (posterWidthPerCell + columns)
    }

    private var posterHeight: CGFloat { gridCell / wideRatio * 2 + resumeSpacing }
    private var posterWidth: CGFloat { posterHeight * posterRatio }

    var body: some View {
        if isWide {
            VStack(spacing: resumeSpacing) {
                resumeStrip
                ScrollBar(extent: stripExtent)
            }
        } else {
            VStack(spacing: resumeSpacing) {
                if let hero = items.first {
                    ItemButton(item: hero, row: row, route: Route(playing: hero)) { ResumeHero(item: hero) }
                }
                pagedCards
            }
            .padding(.horizontal, margin)
        }
    }

    private var resumeStrip: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            LazyHStack(alignment: .top, spacing: resumeSpacing) {
                if let hero = items.first {
                    ItemButton(item: hero, row: row, route: Route(playing: hero)) { ResumePosterHero(item: hero) }
                        .frame(width: posterWidth)
                }
                ForEach(Array(cardColumns.enumerated()), id: \.offset) { _, column in
                    VStack(spacing: resumeSpacing) {
                        ForEach(column, id: \.listId) { item in
                            ItemButton(item: item, row: row, route: Route(playing: item)) { ResumeCard(item: item) }
                        }
                    }
                    .frame(width: gridCell)
                }
            }
            .scrollTargetLayout()
            .measuringScrollContent($stripExtent, leadingMargin: margin)
        }
        .measuringScrollView($stripExtent, margins: margin * 2)
        .contentMargins(.horizontal, margin, for: .scrollContent)
        .scrollTargetBehavior(.viewAligned)
        .scrollClipDisabled()
    }

    private var cardColumns: [[MediaItem]] {
        stride(from: 0, to: cards.count, by: rows).map { Array(cards[$0..<min($0 + rows, cards.count)]) }
    }

    private var pagedCards: some View {
        PagedRow(pageCount: pages.count, spacing: resumeSpacing) { index in
            ResumeGrid(columns: visibleColumns, rows: rows, spacing: resumeSpacing) {
                ForEach(pages[index], id: \.listId) { item in
                    ItemButton(item: item, row: row, route: Route(playing: item)) { ResumeCard(item: item) }
                }
            }
        }
    }

    private func chunks(_ items: [MediaItem]) -> [[MediaItem]] {
        let size = visibleColumns * rows
        return stride(from: 0, to: items.count, by: size).map { Array(items[$0..<min($0 + size, items.count)]) }
    }
}

private struct ResumeGrid: Layout {
    let columns: Int
    let rows: Int
    let spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? 0
        let cell = cellSize(width)
        return CGSize(width: width, height: cell.height * CGFloat(rows) + spacing * CGFloat(rows - 1))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let cell = cellSize(bounds.width)
        for (index, subview) in subviews.enumerated() {
            let origin = CGPoint(
                x: bounds.minX + CGFloat(index / rows) * (cell.width + spacing),
                y: bounds.minY + CGFloat(index % rows) * (cell.height + spacing)
            )
            subview.place(at: origin, proposal: ProposedViewSize(cell))
        }
    }

    private func cellSize(_ width: CGFloat) -> CGSize {
        let cellWidth = max((width - spacing * CGFloat(columns - 1)) / CGFloat(columns), 0)
        return CGSize(width: cellWidth, height: cellWidth / wideRatio)
    }
}

private let resumeSpacing: CGFloat = 14

private struct ResumeHero: View {
    let item: MediaItem

    var body: some View {
        Artwork(imageUrl: item.wideArtUrl, aspectRatio: wideRatio, radius: Radius.xl)
            .overlay(alignment: .bottomLeading) {
                ZStack(alignment: .bottomLeading) {
                    artShade
                    HStack(alignment: .center, spacing: Space.s) {
                        VStack(alignment: .leading, spacing: 3) {
                            Text(item.headline).textStyle(.title).foregroundStyle(.white).lineLimit(2)
                            if let label = item.resumeLabel {
                                Text(label).textStyle(.secondary).foregroundStyle(.white.opacity(0.85)).lineLimit(2)
                            }
                        }
                        Spacer(minLength: 0)
                        PlayButton(size: 64, progress: item.progressFraction?.doubleValue ?? 0, isProminent: true) {}
                            .allowsHitTesting(false)
                    }
                    .padding(Space.l)
                }
                .clipShape(.rect(cornerRadius: Radius.xl))
            }
    }
}

private struct ResumePosterHero: View {
    let item: MediaItem

    var body: some View {
        Artwork(imageUrl: item.portraitArtUrl ?? item.wideArtUrl, aspectRatio: posterRatio, radius: Radius.xl)
            .overlay(alignment: .bottomLeading) {
                ZStack(alignment: .bottomLeading) {
                    artShade
                    VStack(alignment: .leading, spacing: 3) {
                        PlayButton(size: 52, progress: item.progressFraction?.doubleValue ?? 0, isProminent: true) {}
                            .allowsHitTesting(false)
                            .padding(.bottom, Space.s)
                        Text(item.headline).textStyle(.title).foregroundStyle(.white).lineLimit(3)
                        if let label = item.resumeLabel {
                            Text(label).textStyle(.secondary).foregroundStyle(.white.opacity(0.85)).lineLimit(2)
                        }
                    }
                    .padding(Space.l)
                }
                .clipShape(.rect(cornerRadius: Radius.xl))
            }
    }
}

private struct ResumeCard: View {
    let item: MediaItem

    var body: some View {
        Artwork(imageUrl: item.wideArtUrl, aspectRatio: wideRatio, radius: Radius.l)
            .overlay(alignment: .bottomLeading) {
                ZStack(alignment: .bottomLeading) {
                    artShade
                    VStack(alignment: .leading, spacing: 1) {
                        Text(item.headline).textStyle(.bodyStrong).foregroundStyle(.white).lineLimit(1)
                        if let episode = item.episodeLabel {
                            Text(episode).textStyle(.secondary).foregroundStyle(.white.opacity(0.85)).lineLimit(1)
                        }
                        if let label = item.timeLeftLabel {
                            Text(label).textStyle(.secondary).foregroundStyle(.white.opacity(0.85)).lineLimit(1)
                        }
                    }
                    .padding(Space.s)
                    if let progress = item.progressFraction {
                        ProgressBar(fraction: progress.doubleValue)
                    }
                }
                .clipShape(.rect(cornerRadius: Radius.l))
            }
    }
}

private struct ItemsRow: View {
    let section: HomeSectionItems
    let inset: CGFloat
    let showsMediaBadges: Bool
    @Environment(\.windowLayout) private var layout

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            SectionHeader(text: section.title, seeAll: Route(seeAll: section.seeAll)).padding(.horizontal, inset)
            PosterStrip(
                items: section.items,
                row: section.row,
                inset: inset,
                showsMediaBadges: showsMediaBadges,
                visibleCount: layout.isTablet ? layout.fitColumns(minWidth: 120, spacing: Space.l) : nil
            )
        }
    }
}

private let artShade = LinearGradient(colors: [.clear, .black.opacity(0.8)], startPoint: .center, endPoint: .bottom)
