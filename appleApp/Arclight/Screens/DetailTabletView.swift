import Shared
import SwiftUI

struct TabletDetail: View {
    let store: DetailStore
    let showsMediaBadges: Bool
    @Binding var sheet: DetailSheet?
    @State private var viewport: CGFloat = 0
    @State private var backdropOpacity = 1.0
    @State private var isCollapsed = false
    @Environment(\.theme) private var theme
    @Environment(\.dismiss) private var dismiss
    @Environment(\.blursEpisodeBackdrops) private var blursEpisodes
    @Environment(\.episodesUseShowArt) private var episodesUseShowArt

    private var state: DetailState { store.state }

    var body: some View {
        ScrollView {
            if let item = state.item {
                VStack(alignment: .leading, spacing: sectionSpacing) {
                    if item.type == .series {
                        showOpening(item)
                        trackRows.padding(.horizontal, heroInset)
                    } else {
                        movieHero(item)
                    }
                    sections(item).padding(.horizontal, tabletInset)
                }
                .padding(.bottom, Space.xxl)
                .frame(maxWidth: .infinity, alignment: .leading)
                .locksTopBounce()
            } else if let error = state.error {
                Text(error.userMessage).textStyle(.body).foregroundStyle(theme.colors.muted).padding(.top, 120)
            }
        }
        .onGeometryChange(for: CGFloat.self, of: \.size.height) { viewport = $0 }
        .onScrollGeometryChange(for: Double.self, of: { dimmedOpacity(scrolledBy: $0.contentOffset.y + $0.contentInsets.top) }) { backdropOpacity = $1 }
        .background(alignment: .top) {
            Backdrop(imageUrl: state.item?.detailBackdropUrl(episodesUseShowArt: episodesUseShowArt), height: nil, opacity: backdropOpacity, fadesLeading: true, bottomOpacity: backdropBottomOpacity, blurs: state.item?.type == .episode ? blursEpisodes : nil)
        }
        .overlay(alignment: .top) {
            HeroBar(title: state.item?.title ?? "", isCollapsed: isCollapsed, inset: tabletInset) {
                CircleButton(icon: .back, label: "Back") { dismiss() }
                Spacer()
            }
        }
    }

    private func showOpening(_ item: MediaItem) -> some View {
        BottomPinnedStack(minHeight: max(viewport - heroTop - Space.l, 0), spacing: Space.xl) {
            TabletHeroInfo(item: item, store: store, sheet: $sheet, isTitleHidden: $isCollapsed).padding(.horizontal, heroInset)
            TabletSeasonEpisodes(store: store).padding(.horizontal, tabletInset)
        }
        .padding(.top, heroTop)
    }

    private func movieHero(_ item: MediaItem) -> some View {
        VStack(alignment: .leading, spacing: Space.xxl) {
            TabletHeroInfo(item: item, store: store, sheet: $sheet, isTitleHidden: $isCollapsed)
            trackRows
        }
        .padding(.horizontal, heroInset)
        .padding(.top, heroTop)
    }

    @ViewBuilder
    private var trackRows: some View {
        if let tracks = state.tracks {
            TrackRows(store: store, tracks: tracks, sheet: $sheet).frame(maxWidth: trackCardWidth)
        }
    }

    @ViewBuilder
    private func sections(_ item: MediaItem) -> some View {
        if !state.seasonExtras.isEmpty {
            ExtrasRow(title: state.seasonExtrasTitle, extras: state.seasonExtras, start: state.extraStart)
        }
        if !item.details.cast.isEmpty {
            CastRow(sourceId: item.sourceIdValue, cast: item.details.cast)
        }
        if !state.extrasRow.isEmpty {
            ExtrasRow(extras: state.extrasRow, start: state.extraStart)
        }
        if !state.similar.isEmpty {
            VStack(alignment: .leading, spacing: Space.s) {
                SectionHeader(text: "More like this")
                PosterStrip(items: state.similar, inset: 0, showsMediaBadges: showsMediaBadges).scrollClipDisabled()
            }
        }
    }
}

private struct TabletHeroInfo: View {
    let item: MediaItem
    let store: DetailStore
    @Binding var sheet: DetailSheet?
    @Binding var isTitleHidden: Bool
    @Environment(\.theme) private var theme
    @Environment(\.windowLayout) private var layout

    private var barBottom: CGFloat { layout.safeArea.top + layout.topClearance + Control.iconButton }

    var body: some View {
        let barBottom = barBottom
        VStack(alignment: .leading, spacing: Space.m) {
            if let heading = item.episodeHeading {
                Text(heading).textStyle(.bodyStrong).foregroundStyle(theme.colors.accent)
            }
            title.onGeometryChange(for: Bool.self, of: { $0.frame(in: .global).maxY < barBottom }) { isTitleHidden = $0 }
            Facts(item: item, state: store.state, alignment: .leading)
            if !store.state.badges.isEmpty { Pills(labels: store.state.badges) }
            if let overview = item.overview, !overview.isEmpty {
                Overview(text: overview).padding(.top, Space.xxs)
            }
            PlayActions(store: store, sheet: $sheet, isInline: true).padding(.top, Space.xs)
        }
        .frame(maxWidth: infoWidth, alignment: .leading)
    }

    @ViewBuilder
    private var title: some View {
        if item.type != .episode, let logo = item.logoUrl {
            LogoImage(url: logo, title: item.title, maxHeight: 120, alignment: .leading).frame(maxWidth: 400, alignment: .leading)
        } else {
            Text(item.title).textStyle(.largeTitle)
        }
    }
}

private struct BottomPinnedStack: Layout {
    let minHeight: CGFloat
    let spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let sizes = subviews.map { $0.sizeThatFits(ProposedViewSize(width: proposal.width, height: nil)) }
        let content = sizes.reduce(0) { $0 + $1.height } + spacing * CGFloat(max(subviews.count - 1, 0))
        return CGSize(width: proposal.width ?? sizes.map(\.width).max() ?? 0, height: max(content, minHeight))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        guard let top = subviews.first, let bottom = subviews.last, subviews.count == 2 else { return }
        let width = ProposedViewSize(width: bounds.width, height: nil)
        let bottomHeight = bottom.sizeThatFits(width).height
        top.place(at: CGPoint(x: bounds.minX, y: bounds.maxY - bottomHeight - spacing), anchor: .bottomLeading, proposal: width)
        bottom.place(at: CGPoint(x: bounds.minX, y: bounds.maxY), anchor: .bottomLeading, proposal: width)
    }
}

private struct TabletSeasonEpisodes: View {
    let store: DetailStore
    @Environment(\.windowLayout) private var layout

    private var state: DetailState { store.state }

    var body: some View {
        VStack(alignment: .leading, spacing: Space.l) {
            if state.seasons.count > 1 {
                seasonPicker
            }
            if let error = state.episodesError {
                ErrorCard(message: error.userMessage) { store.viewModel.onAction(action: DetailActionRefresh.shared) }
            }
            EpisodeStrip(
                episodes: state.episodes,
                currentId: state.playTarget?.idValue,
                perPage: layout.fitColumns(minWidth: episodeMinWidth, spacing: tabletGridSpacing),
                startKey: "\(state.seasonIdValue ?? "")/\(state.playTarget?.idValue ?? "")"
            )
        }
    }

    private var seasonPicker: some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal, showsIndicators: false) {
                SegmentedControl(options: state.seasons.map { (value: $0.idValue, label: $0.title) }, selection: seasonBinding, fillsWidth: false)
            }
            .scrollClipDisabled()
            .onAppear { proxy.scrollTo(state.seasonIdValue ?? "", anchor: .center) }
        }
    }

    private var seasonBinding: Binding<String> {
        Binding(
            get: { state.seasonIdValue ?? "" },
            set: { id in
                guard let season = state.seasons.first(where: { $0.idValue == id }) else { return }
                store.viewModel.onAction(action: DetailActionSelectSeason(seasonId: season.id))
            }
        )
    }
}

private struct EpisodeStrip: View {
    let episodes: [MediaItem]
    let currentId: String?
    let perPage: Int
    let startKey: String
    @State private var leadingIndex: Int?
    @State private var extent = ScrollExtent()

    private var startIndex: Int {
        let current = episodes.first { $0.idValue == currentId }?.id
        return Int(EpisodeStripKt.episodeStripStart(episodes: episodes, currentId: current))
    }

    var body: some View {
        VStack(spacing: tabletGridSpacing) {
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(alignment: .top, spacing: tabletGridSpacing) {
                    ForEach(Array(episodes.enumerated()), id: \.offset) { _, episode in
                        ItemButton(item: episode, route: Route(opening: episode)) {
                            EpisodeCard(item: episode, isCurrent: episode.idValue == currentId)
                        }
                        .containerRelativeFrame(.horizontal, count: perPage, spacing: tabletGridSpacing)
                    }
                }
                .scrollTargetLayout()
                .measuringScrollContent($extent)
            }
            .measuringScrollView($extent)
            .scrollPosition(id: $leadingIndex, anchor: .leading)
            .scrollClipDisabled()
            .onAppear { leadingIndex = startIndex }
            .onChange(of: startKey) { leadingIndex = startIndex }
            ScrollBar(extent: extent)
        }
    }
}

nonisolated private func dimmedOpacity(scrolledBy offset: CGFloat) -> Double {
    let progress = min(max(offset / backdropDimDistance, 0), 1)
    let opacity = 1 - (1 - scrolledBackdropOpacity) * progress
    return (opacity * 50).rounded() / 50
}

nonisolated private let backdropDimDistance: CGFloat = 320
nonisolated private let scrolledBackdropOpacity = 0.3
private let backdropBottomOpacity = 0.2
private let sectionSpacing: CGFloat = 30
private let heroInset: CGFloat = 60
private let heroTop: CGFloat = 72
private let infoWidth: CGFloat = 500
private let trackCardWidth: CGFloat = 400
private let episodeMinWidth: CGFloat = 240
