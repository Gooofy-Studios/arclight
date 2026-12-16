import Shared
import SwiftUI

struct HomeView: View {
    let isWide: Bool
    let showsMediaBadges: Bool
    let profile: ProfileTile?
    let onProfiles: () -> Void
    let onNeedsServer: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.homeViewModel(), state: \.state) }) { store in
            HomeContent(store: store, isWide: isWide, showsMediaBadges: showsMediaBadges, profile: profile, onProfiles: onProfiles, onNeedsServer: onNeedsServer)
        }
        .denScreen()
    }
}

private struct HomeContent: View {
    let store: ViewModelStore<HomeViewModel, HomeState>
    let isWide: Bool
    let showsMediaBadges: Bool
    let profile: ProfileTile?
    let onProfiles: () -> Void
    let onNeedsServer: () -> Void
    @State private var hasAppeared = false
    @Environment(\.theme) private var theme

    private var inset: CGFloat { isWide ? 40 : Space.xl }
    private var state: HomeState { store.state }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xxl) {
                VStack(alignment: .leading, spacing: Space.l) {
                    if !isWide || profile != nil {
                        HStack {
                            if !isWide { Wordmark() }
                            Spacer()
                            if let profile {
                                Button(action: onProfiles) { ProfileFace(initial: profile.initial, avatar: profile.avatar, size: 38) }
                                    .buttonStyle(.plain)
                                    .accessibilityLabel("Switch profile")
                            }
                        }
                    }
                    greeting
                }
                .padding(.horizontal, inset)
                ForEach(Array(state.sections.enumerated()), id: \.offset) { _, section in
                    sectionView(section)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, Space.xs)
            .padding(.bottom, Space.xl)
        }
        .refreshable { refresh() }
        .onAppear {
            if hasAppeared { refresh() }
            hasAppeared = true
            if !state.hasServers { onNeedsServer() }
        }
        .onChange(of: state.hasServers) { _, hasServers in if !hasServers { onNeedsServer() } }
    }

    private var failedServers: [ServerSection] { state.servers.filter { $0.error != nil } }

    @ViewBuilder private func sectionView(_ section: HomeSection) -> some View {
        switch onEnum(of: section) {
        case .continueWatching(let section):
            ContinueWatching(items: section.items, isWide: isWide).padding(.horizontal, inset - Space.xxs)
        case .nextUp(let section):
            NextUp(items: section.items, inset: inset)
        case .libraries(let section):
            if !section.libraries.isEmpty || !failedServers.isEmpty {
                MyLibrary(libraries: section.libraries, failedServers: failedServers, inset: inset)
            }
        case .items(let section):
            ItemsRow(section: section, inset: inset, showsMediaBadges: showsMediaBadges)
        }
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
    let isWide: Bool
    @State private var page: Int? = 0

    private var visibleColumns: Int { isWide ? 4 : 2 }
    private var cards: [MediaItem] { Array(items.dropFirst()) }
    private var rows: Int { cards.count > visibleColumns ? 2 : 1 }

    private var pages: [[[MediaItem]]] {
        let columns = stride(from: 0, to: cards.count, by: rows).map { Array(cards[$0..<min($0 + rows, cards.count)]) }
        return stride(from: 0, to: columns.count, by: visibleColumns).map { Array(columns[$0..<min($0 + visibleColumns, columns.count)]) }
    }

    var body: some View {
        VStack(spacing: resumeSpacing) {
            if let hero = items.first {
                NavigationLink(value: Route(playing: hero)) {
                    ResumeHero(item: hero, ratio: isWide ? 21 / 9 : wideRatio)
                }
                .buttonStyle(.plain)
            }
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(alignment: .top, spacing: resumeSpacing) {
                    ForEach(Array(pages.enumerated()), id: \.offset) { index, columns in
                        ResumePage(columns: columns, visibleColumns: visibleColumns)
                            .containerRelativeFrame(.horizontal)
                            .id(index)
                    }
                }
                .scrollTargetLayout()
            }
            .scrollTargetBehavior(.viewAligned)
            .scrollPosition(id: $page)
            .scrollClipDisabled()
            if pages.count > 1 {
                PageDots(count: pages.count, current: page ?? 0)
            }
        }
    }
}

private struct ResumePage: View {
    let columns: [[MediaItem]]
    let visibleColumns: Int

    var body: some View {
        HStack(alignment: .top, spacing: resumeSpacing) {
            ForEach(0..<visibleColumns, id: \.self) { index in
                VStack(spacing: resumeSpacing) {
                    ForEach(index < columns.count ? columns[index] : [], id: \.listId) { item in
                        NavigationLink(value: Route(playing: item)) { ResumeCard(item: item) }
                            .buttonStyle(.plain)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .top)
            }
        }
    }
}

private let resumeSpacing: CGFloat = 14

private struct ResumeHero: View {
    let item: MediaItem
    let ratio: CGFloat

    var body: some View {
        Artwork(imageUrl: item.thumbUrl, aspectRatio: ratio, radius: Radius.xl)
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

private struct ResumeCard: View {
    let item: MediaItem

    var body: some View {
        Artwork(imageUrl: item.thumbUrl, aspectRatio: wideRatio, radius: Radius.l)
            .overlay(alignment: .bottomLeading) {
                ZStack(alignment: .bottomLeading) {
                    artShade
                    VStack(alignment: .leading, spacing: 1) {
                        Text(item.headline).textStyle(.bodyStrong).foregroundStyle(.white).lineLimit(1)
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

private struct NextUp: View {
    let items: [MediaItem]
    let inset: CGFloat

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            SectionHeader(text: "Next up").padding(.horizontal, inset)
            ForEach(items, id: \.listId) { item in
                NavigationLink(value: Route(playing: item)) {
                    MediaRow(title: item.headline, subtitle: item.episodeLabel, imageUrl: item.thumbUrl, imageWidth: 136, imageRatio: wideRatio, isCard: true) {
                        PlayButton {}.allowsHitTesting(false).padding(.trailing, Space.xs)
                    }
                }
                .buttonStyle(.plain)
                .padding(.horizontal, inset - Space.xxs)
            }
        }
    }
}

private struct ItemsRow: View {
    let section: HomeSectionItems
    let inset: CGFloat
    let showsMediaBadges: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            SectionHeader(text: section.title).padding(.horizontal, inset)
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(alignment: .top, spacing: Space.s) {
                    ForEach(section.items, id: \.listId) { item in
                        NavigationLink(value: Route(opening: item)) {
                            PosterCard(
                                title: item.headline,
                                imageUrl: item.posterUrl,
                                subtitle: item.year.map { "\($0)" },
                                badge: showsMediaBadges ? item.qualityBadge : nil,
                                isWatched: item.userData.played
                            )
                            .frame(width: 132)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, inset - Space.xxs)
                .padding(.vertical, Space.xs)
            }
        }
    }
}

private struct MyLibrary: View {
    let libraries: [LibraryGroup]
    let failedServers: [ServerSection]
    let inset: CGFloat
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            SectionHeader(text: "My Library").padding(.horizontal, inset)
            ForEach(failedServers, id: \.sourceIdValue) { server in
                Text("\(server.name): \(server.error?.userMessage ?? "")")
                    .textStyle(.secondary)
                    .foregroundStyle(theme.colors.accent)
                    .padding(.horizontal, inset)
            }
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(spacing: Space.s) {
                    ForEach(libraries, id: \.name) { library in
                        NavigationLink(value: Route(library: library)) { LibraryCard(library: library) }
                            .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, inset - Space.xxs)
                .padding(.vertical, Space.xs)
            }
        }
    }
}

private struct LibraryCard: View {
    let library: LibraryGroup

    var body: some View {
        Artwork(imageUrl: library.imageUrl, aspectRatio: wideRatio, radius: Radius.l)
            .frame(width: 168)
            .overlay(alignment: .bottomLeading) {
                ZStack(alignment: .bottomLeading) {
                    artShade
                    Text(library.name).textStyle(.bodyStrong).foregroundStyle(.white).padding(Space.s)
                }
                .clipShape(.rect(cornerRadius: Radius.l))
            }
    }
}

private let artShade = LinearGradient(colors: [.clear, .black.opacity(0.8)], startPoint: .center, endPoint: .bottom)
