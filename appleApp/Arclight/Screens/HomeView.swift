import Shared
import SwiftUI

struct HomeView: View {
    let isWide: Bool
    let showsMediaBadges: Bool
    let isCarouselOn: Bool
    let profile: ProfileTile?
    let isPro: Bool
    let onProfiles: () -> Void
    let onNeedsServer: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.homeViewModel(), state: \.state) }) { store in
            HomeContent(store: store, isWide: isWide, showsMediaBadges: showsMediaBadges, isCarouselOn: isCarouselOn, profile: profile, isPro: isPro, onProfiles: onProfiles, onNeedsServer: onNeedsServer)
        }
        .denScreen(showsAmbient: true)
    }
}

private struct HomeContent: View {
    let store: ViewModelStore<HomeViewModel, HomeState>
    let isWide: Bool
    let showsMediaBadges: Bool
    let isCarouselOn: Bool
    let profile: ProfileTile?
    let isPro: Bool
    let onProfiles: () -> Void
    let onNeedsServer: () -> Void
    @State private var hasAppeared = false
    @State private var isScrolled = false
    @State private var wordmarkSpot: CGPoint?
    @Environment(\.theme) private var theme
    @Environment(\.navigate) private var navigate
    @Environment(\.openPaywall) private var openPaywall

    private static var riseDistance: CGFloat { 48 }

    private var inset: CGFloat { isWide ? 40 : Space.xl }
    private var splash: SplashHandoff { .shared }
    private var state: HomeState { store.state }

    private var showsCarousel: Bool { isCarouselOn && !state.picks.isEmpty }

    var body: some View {
        GeometryReader { proxy in
            ScrollView {
                VStack(alignment: .leading, spacing: Space.xxl) {
                    if showsCarousel {
                        HomeCarousel(picks: state.picks, topInset: proxy.safeAreaInsets.top) { header.padding(.horizontal, inset) }
                    } else {
                        VStack(alignment: .leading, spacing: Space.l) {
                            header
                            greeting
                        }
                        .padding(.horizontal, inset)
                    }
                    if state.isOffTheAir {
                        OffTheAirCard(
                            title: HomeCopy.shared.OFF_THE_AIR,
                            notice: state.unreachableNotice ?? "",
                            retryLabel: HomeCopy.shared.TRY_AGAIN,
                            tuningLabel: HomeCopy.shared.TUNING_IN,
                            isTuning: state.isRetrying
                        ) { store.viewModel.onAction(action: HomeActionRetry.shared) }
                            .padding(.horizontal, inset)
                    }
                    ForEach(Array(state.sections.enumerated()), id: \.offset) { index, section in
                        sectionView(section).rowArrival(index)
                    }
                    editHomeButton.padding(.horizontal, inset - Space.xxs)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.top, showsCarousel ? 0 : Space.xs)
                .padding(.bottom, Space.xl)
                .locksTopBounce()
            }
            .onScrollGeometryChange(for: Bool.self) { $0.contentOffset.y + $0.contentInsets.top > 0.5 } action: { isScrolled = $1 }
            .ignoresSafeArea(edges: showsCarousel ? .top : [])
        }
        .offset(y: splash.isHomeRaised ? 0 : Self.riseDistance)
        .overlay(alignment: .topLeading) { pinnedWordmark }
        .overlay(alignment: .bottom) {
            if let toast = toastText {
                Toast(text: toast, actionLabel: toastNotice != nil ? HomeCopy.shared.TRY_AGAIN : nil, action: refresh)
                    .padding(.bottom, Space.xs)
            }
        }
        .animation(.snappy, value: toastText)
        .onAppear {
            if hasAppeared { refresh() }
            hasAppeared = true
            if !state.hasServers { onNeedsServer() }
        }
        .onChange(of: state.hasServers) { _, hasServers in if !hasServers { onNeedsServer() } }
    }

    @ViewBuilder private var pinnedWordmark: some View {
        if let wordmarkSpot {
            CollapsingWordmark(isCollapsed: isScrolled)
                .opacity(splash.isShowing ? 0 : 1)
                .offset(x: wordmarkSpot.x, y: wordmarkSpot.y)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                .ignoresSafeArea()
                .allowsHitTesting(false)
        }
    }

    private var header: some View {
        HStack {
            Wordmark()
                .opacity(0)
                .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { frame in
                    guard !isScrolled else { return }
                    wordmarkSpot = frame.origin
                    if splash.isShowing { splash.landing = WordmarkLanding(frame: frame, theme: theme) }
                }
            Spacer()
            if let profile {
                Button(action: onProfiles) { ProfileFace(initial: profile.initial, avatar: profile.avatar, size: 38).avatarRing() }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Switch profile")
            }
        }
    }

    @ViewBuilder private func sectionView(_ section: HomeSection) -> some View {
        switch onEnum(of: section) {
        case .continueWatching(let section):
            VStack(alignment: .leading, spacing: Space.s) {
                SectionHeader(text: section.row.title).padding(.horizontal, inset)
                ContinueWatching(items: section.items, row: section.row, isWide: isWide, margin: inset - Space.xxs)
            }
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

    private var toastNotice: String? {
        state.isOffTheAir ? nil : state.unreachableNotice
    }

    private var toastText: String? {
        toastNotice ?? (state.isBackOnAir ? HomeCopy.shared.BACK_ON_AIR : nil)
    }

    private func refresh() {
        store.viewModel.onAction(action: HomeActionRefresh.shared)
    }

    private var greeting: some View {
        VStack(alignment: .leading, spacing: 7) {
            TypedGreeting(text: HomeGreeting.shared.forHour(hour: Int32(Calendar.current.component(.hour, from: .now))))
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

    private static let columns = 2
    private static let heroShare: CGFloat = 1.55

    private var cards: [MediaItem] { Array(items.dropFirst()) }
    private var rows: Int { isWide || cards.count > Self.columns ? 2 : 1 }
    private var pages: [[MediaItem]] { chunks(cards) }

    private var gridWidth: CGFloat { layout.size.width - margin * 2 }

    private var gridCell: CGFloat {
        let columns = CGFloat(Self.columns)
        return (gridWidth - columns * resumeSpacing) / (Self.heroShare + columns)
    }

    private var heroHeight: CGFloat { gridCell / wideRatio * 2 + resumeSpacing }
    private var heroWidth: CGFloat { gridCell * Self.heroShare }

    var body: some View {
        if isWide {
            VStack(spacing: resumeSpacing) {
                resumeStrip
                ScrollBar(extent: stripExtent)
            }
        } else {
            VStack(spacing: resumeSpacing) {
                if let hero = items.first {
                    ItemButton(item: hero, row: row, route: Route(playing: hero)) { ResumeHero(item: hero, size: .phone, aspectRatio: wideRatio) }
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
                    ItemButton(item: hero, row: row, route: Route(playing: hero)) { ResumeHero(item: hero, size: .tablet, aspectRatio: heroWidth / heroHeight) }
                        .frame(width: heroWidth)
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
            ResumeGrid(columns: Self.columns, rows: rows, spacing: resumeSpacing) {
                ForEach(pages[index], id: \.listId) { item in
                    ItemButton(item: item, row: row, route: Route(playing: item)) { ResumeCard(item: item) }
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

private struct ResumeHeroSize {
    let logoHeight: CGFloat
    let play: CGFloat
    let padding: CGFloat

    static let tablet = ResumeHeroSize(logoHeight: 40, play: 60, padding: 18)
    static let phone = ResumeHeroSize(logoHeight: 30, play: 48, padding: 14)
}

private struct ResumeHero: View {
    let item: MediaItem
    let size: ResumeHeroSize
    let aspectRatio: CGFloat

    private static let logoWidth: CGFloat = 240

    var body: some View {
        Artwork(imageUrl: item.wideArtUrl, aspectRatio: aspectRatio, radius: Radius.xl)
            .overlay(alignment: .bottomLeading) {
                ZStack(alignment: .bottomLeading) {
                    artShade
                    VStack(alignment: .leading, spacing: Space.s) {
                        HStack(alignment: .bottom, spacing: Space.s) {
                            VStack(alignment: .leading, spacing: Space.xs) {
                                title
                                if let label = item.resumeLabel {
                                    Text(label).textStyle(.secondary).foregroundStyle(.white.opacity(0.85)).lineLimit(2)
                                }
                            }
                            Spacer(minLength: 0)
                            RingPlay(size: size.play, progress: item.progressFraction?.doubleValue ?? 0)
                        }
                        if let progress = item.progressFraction {
                            Filament(fraction: progress.doubleValue)
                        }
                    }
                    .padding(size.padding)
                }
                .clipShape(.rect(cornerRadius: Radius.xl))
            }
    }

    @ViewBuilder private var title: some View {
        if let logo = item.logoUrl {
            LogoImage(url: logo, maxHeight: size.logoHeight, alignment: .leading, maxWidth: Self.logoWidth)
        } else {
            Text(item.headline).textStyle(.title).foregroundStyle(.white).lineLimit(2)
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
                                .contentTransition(.numericText())
                                .animation(.snappy, value: label)
                        }
                    }
                    .padding(Space.s)
                    if let progress = item.progressFraction {
                        Filament(fraction: progress.doubleValue)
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
