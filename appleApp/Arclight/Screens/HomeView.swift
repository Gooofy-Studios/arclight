import Shared
import SwiftUI

struct HomeView: View {
    let isWide: Bool
    let showsMediaBadges: Bool
    let isCarouselOn: Bool
    let carouselResumes: Bool
    let resumeCardsPlay: Bool
    let tintsPage: Bool
    let profile: ProfileTile?
    let onProfiles: () -> Void
    let onNeedsServer: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.homeViewModel(), state: \.state) }) { store in
            HomeContent(store: store, isWide: isWide, showsMediaBadges: showsMediaBadges, isCarouselOn: isCarouselOn, carouselResumes: carouselResumes, resumeCardsPlay: resumeCardsPlay, tintsPage: tintsPage, profile: profile, onProfiles: onProfiles, onNeedsServer: onNeedsServer)
        }
        .denScreen(showsAmbient: true)
    }
}

private struct HomeContent: View {
    let store: ViewModelStore<HomeViewModel, HomeState>
    let isWide: Bool
    let showsMediaBadges: Bool
    let isCarouselOn: Bool
    let carouselResumes: Bool
    let resumeCardsPlay: Bool
    let tintsPage: Bool
    let profile: ProfileTile?
    let onProfiles: () -> Void
    let onNeedsServer: () -> Void
    @State private var hasAppeared = false
    @State private var tint = HomeTint()
    @Environment(\.theme) private var theme
    @Environment(\.navigate) private var navigate
    @Environment(\.homeRefreshes) private var homeRefreshes

    private static var pageSpace: String { "homePage" }
    private static var loadingShare: CGFloat { 0.7 }

    private var inset: CGFloat { isWide ? 40 : Space.xl }
    private var splash: SplashHandoff { .shared }
    private var state: HomeState { store.state }

    private var picks: [HomePick] { state.carouselPicks(resumes: carouselResumes) }
    private var showsCarousel: Bool { isCarouselOn && !picks.isEmpty }

    var body: some View {
        GeometryReader { proxy in
            let restingTop = showsCarousel ? 0 : proxy.safeAreaInsets.top
            ScrollView {
                VStack(alignment: .leading, spacing: Space.xxl) {
                    if showsCarousel {
                        HomeCarousel(picks: picks, topInset: proxy.safeAreaInsets.top, tint: tint) { header(restingTop: restingTop).padding(.horizontal, inset) }
                            .id(picks.count)
                    } else {
                        VStack(alignment: .leading, spacing: Space.l) {
                            header(restingTop: restingTop)
                            if !state.isAwaitingRows { greeting }
                        }
                        .padding(.horizontal, inset)
                    }
                    if let notice = state.offTheAirNotice {
                        OffTheAirCard(
                            title: HomeCopy.shared.OFF_THE_AIR,
                            notice: notice,
                            retryLabel: HomeCopy.shared.TRY_AGAIN,
                            tuningLabel: HomeCopy.shared.TUNING_IN,
                            isTuning: state.isRetrying,
                            onRetry: retry
                        )
                        .padding(.horizontal, inset)
                    }
                    if state.isAwaitingRows {
                        if showsCarousel {
                            LoadingPosters()
                        } else {
                            LibraryLoading().frame(minHeight: proxy.size.height * Self.loadingShare)
                        }
                    }
                    ForEach(Array(state.sections.enumerated()), id: \.offset) { index, section in
                        sectionView(section).rowArrival(index)
                    }
                    if !state.isAwaitingRows { editHomeButton.padding(.horizontal, inset - Space.xxs) }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.top, showsCarousel ? 0 : Space.xs)
                .padding(.bottom, Space.xl)
                .locksTopBounce()
                .coordinateSpace(.named(Self.pageSpace))
            }
            .scrollsToTopOnTabReselect()
            .ignoresSafeArea(edges: showsCarousel ? .top : [])
            .shadesStatusBar()
        }
        .background { if showsCarousel, tintsPage { PageTint(tint: tint) } }
        .overlay(alignment: .bottom) {
            if let toast = toastText {
                Toast(
                    text: toast,
                    actionLabel: state.toastNotice != nil ? HomeCopy.shared.TRY_AGAIN : nil,
                    action: retry,
                    onDismiss: { store.viewModel.onAction(action: HomeActionDismissNotice.shared) }
                )
                .padding(.bottom, Space.xs)
            }
        }
        .animation(.snappy, value: toastText)
        .onAppear {
            if hasAppeared { refresh() }
            hasAppeared = true
            if !state.hasServers { onNeedsServer() }
        }
        .onChange(of: homeRefreshes) { refresh() }
        .onChange(of: state.hasServers) { _, hasServers in if !hasServers { onNeedsServer() } }
    }

    private func header(restingTop: CGFloat) -> some View {
        HStack(spacing: Space.s) {
            Wordmark()
                .opacity(splash.carriesWordmark ? 0 : 1)
                .onGeometryChange(for: CGRect.self) { $0.frame(in: .named(Self.pageSpace)).offsetBy(dx: 0, dy: restingTop) } action: { frame in
                    if splash.isShowing { splash.landing = WordmarkLanding(frame: frame, theme: theme) }
                }
            Spacer()
            if let menu = state.serverMenu {
                HomeServerButton(menu: menu, outage: state.outageNotice, onRetry: retry) { store.viewModel.onAction(action: HomeActionChooseServer(sourceId: $0)) }
            } else if let notice = state.outageNotice {
                HomeOutageButton(notice: notice, onRetry: retry)
            }
            avatar
        }
    }

    @ViewBuilder private var avatar: some View {
        if let profile {
            Button(action: onProfiles) { ProfileFace(initial: profile.initial, avatar: profile.avatar, size: 38).avatarRing() }
                .buttonStyle(.plain)
                .accessibilityLabel("Switch profile")
        }
    }

    @ViewBuilder private func sectionView(_ section: HomeSection) -> some View {
        switch onEnum(of: section) {
        case .continueWatching(let section):
            VStack(alignment: .leading, spacing: Space.s) {
                SectionHeader(text: section.row.title).padding(.horizontal, inset)
                ContinueWatching(items: section.items, row: section.row, isWide: isWide, cardsPlay: resumeCardsPlay, margin: inset - Space.xxs)
            }
        case .items(let section):
            ItemsRow(section: section, inset: inset, showsMediaBadges: showsMediaBadges)
        }
    }

    private var editHomeButton: some View {
        Button { navigate(.homeLayout) } label: {
            ListCard { ListRow("Edit home screen", icon: .layout, subtitle: "Reorder, hide or add rows") }
        }
        .buttonStyle(.plain)
    }

    private var toastText: String? {
        state.toastNotice ?? (state.isBackOnAir ? HomeCopy.shared.BACK_ON_AIR : nil)
    }

    private func retry() {
        store.viewModel.onAction(action: HomeActionRetry.shared)
    }

    private func refresh() {
        store.viewModel.onAction(action: HomeActionRefresh.shared)
    }

    private var greeting: some View {
        VStack(alignment: .leading, spacing: 7) {
            TypedGreeting(text: HomeGreeting.shared.forHour(hour: Int32(Calendar.current.component(.hour, from: .now))))
            if !state.isOffTheAir, let summary {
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
    let cardsPlay: Bool
    let margin: CGFloat
    @State private var stripExtent = ScrollExtent()
    @State private var captionHeight: CGFloat = 0
    @Environment(\.windowLayout) private var layout

    private static let columns = 2

    private var cards: [MediaItem] { Array(items.dropFirst()) }
    private var rows: Int { isWide || cards.count > Self.columns ? 2 : 1 }
    private var pages: [[MediaItem]] { chunks(cards) }

    private var gridWidth: CGFloat { layout.size.width - margin * 2 }

    private var gridCell: CGFloat {
        let columns = CGFloat(Self.columns)
        return max((gridWidth - columns * resumeSpacing - (resumeSpacing + captionHeight) * wideRatio) / (columns + 2), 0)
    }

    private var heroWidth: CGFloat { gridCell * 2 + (resumeSpacing + captionHeight) * wideRatio }

    var body: some View {
        if isWide {
            VStack(spacing: resumeSpacing) {
                resumeStrip
                ScrollBar(extent: stripExtent)
            }
        } else {
            VStack(spacing: resumeSpacing) {
                if let hero = items.first {
                    ItemButton(item: hero, row: row, route: route(for: hero)) { ResumeHero(item: hero, size: .phone, captionHeight: $captionHeight) }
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
                    ItemButton(item: hero, row: row, route: route(for: hero)) { ResumeHero(item: hero, size: .tablet, captionHeight: $captionHeight) }
                        .frame(width: heroWidth)
                }
                ForEach(Array(cardColumns.enumerated()), id: \.offset) { _, column in
                    VStack(spacing: resumeSpacing) {
                        ForEach(column, id: \.listId) { item in
                            ItemButton(item: item, row: row, route: route(for: item)) { ResumeCard(item: item) }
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

    private func route(for item: MediaItem) -> Route {
        cardsPlay ? Route(playing: item) : Route(opening: item)
    }

    private var cardColumns: [[MediaItem]] {
        stride(from: 0, to: cards.count, by: rows).map { Array(cards[$0..<min($0 + rows, cards.count)]) }
    }

    private var pagedCards: some View {
        PagedRow(pageCount: pages.count, spacing: resumeSpacing) { index in
            ResumeGrid(columns: Self.columns, rows: rows, spacing: resumeSpacing) {
                ForEach(pages[index], id: \.listId) { item in
                    ItemButton(item: item, row: row, route: route(for: item)) { ResumeCard(item: item) }
                }
            }
        }
    }

    private func chunks(_ items: [MediaItem]) -> [[MediaItem]] {
        let size = Self.columns * rows
        return stride(from: 0, to: items.count, by: size).map { Array(items[$0..<min($0 + size, items.count)]) }
    }
}

private struct ResumeGrid: Layout {
    let columns: Int
    let rows: Int
    let spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? 0
        let cell = cellSize(width, subviews)
        return CGSize(width: width, height: cell.height * CGFloat(rows) + spacing * CGFloat(rows - 1))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let cell = cellSize(bounds.width, subviews)
        for (index, subview) in subviews.enumerated() {
            let origin = CGPoint(
                x: bounds.minX + CGFloat(index / rows) * (cell.width + spacing),
                y: bounds.minY + CGFloat(index % rows) * (cell.height + spacing)
            )
            subview.place(at: origin, proposal: ProposedViewSize(cell))
        }
    }

    private func cellSize(_ width: CGFloat, _ subviews: Subviews) -> CGSize {
        let cellWidth = max((width - spacing * CGFloat(columns - 1)) / CGFloat(columns), 0)
        let height = subviews.map { $0.sizeThatFits(ProposedViewSize(width: cellWidth, height: nil)).height }.max() ?? 0
        return CGSize(width: cellWidth, height: height)
    }
}

private let resumeSpacing: CGFloat = 14

private struct ResumeHeroSize {
    let play: CGFloat
    let padding: CGFloat

    static let tablet = ResumeHeroSize(play: 60, padding: 18)
    static let phone = ResumeHeroSize(play: 48, padding: 14)
}

private struct ResumeHero: View {
    let item: MediaItem
    let size: ResumeHeroSize
    @Binding var captionHeight: CGFloat
    @Environment(\.navigate) private var navigate

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Artwork(imageUrl: item.wideArtUrl, aspectRatio: wideRatio, radius: Radius.xl)
                .overlay(alignment: .bottom) {
                    VStack(alignment: .trailing, spacing: Space.s) {
                        playButton
                        if let progress = item.progressFraction {
                            Filament(fraction: progress.doubleValue)
                        }
                    }
                    .padding(size.padding)
                }
            ResumeCaption(item: item)
                .onGeometryChange(for: CGFloat.self, of: \.size.height) { captionHeight = $0 }
        }
    }

    private var playButton: some View {
        Button { navigate(Route(playing: item)) } label: {
            RingPlay(size: size.play, progress: Double(item.resumeFraction))
        }
        .buttonStyle(.plain)
        .frame(maxWidth: .infinity, alignment: .trailing)
        .accessibilityLabel("Play")
    }
}

private struct ResumeCard: View {
    let item: MediaItem

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Artwork(imageUrl: item.wideArtUrl, aspectRatio: wideRatio, radius: Radius.l)
                .overlay(alignment: .bottomLeading) {
                    if let progress = item.progressFraction {
                        Filament(fraction: progress.doubleValue)
                            .frame(maxHeight: .infinity, alignment: .bottom)
                            .clipShape(.rect(cornerRadius: Radius.l))
                    }
                }
            ResumeCaption(item: item)
        }
    }
}

private struct ResumeCaption: View {
    let item: MediaItem
    @Environment(\.theme) private var theme

    private static let lineCount = 2

    private var lines: [String] {
        let lines = item.resumeLines
        return lines + Array(repeating: " ", count: Self.lineCount - lines.count)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 1) {
            Text(item.headline).textStyle(.bodyStrong)
            ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
                Text(line)
                    .textStyle(.secondary)
                    .foregroundStyle(theme.colors.muted)
                    .contentTransition(.numericText())
                    .animation(.snappy, value: line)
            }
        }
        .lineLimit(1)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.top, 9)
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
                visibleCount: layout.isTablet ? layout.fitColumns(minWidth: section.isLandscape ? landscapeCardWidth : 120, spacing: Space.l) : nil,
                isLandscape: section.isLandscape
            )
        }
    }
}

private struct TypedGreeting: View {
    private static var step: Duration { .milliseconds(45) }
    @MainActor private static var hasTyped = false

    let text: String
    @State private var typed = 0
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        HStack(spacing: 2) {
            Text(String(text.prefix(typed))).textStyle(.largeTitle)
            if typed < text.count {
                GlowingCaret(width: 3, height: 30, blinks: false)
            }
        }
        .task(id: text) { await type() }
    }

    private func type() async {
        guard !Self.hasTyped, !reducesMotion else {
            typed = text.count
            return
        }
        while typed < text.count, !Task.isCancelled {
            try? await Task.sleep(for: Self.step)
            typed += 1
        }
        Self.hasTyped = true
    }
}
