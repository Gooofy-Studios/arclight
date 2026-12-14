import Shared
import SwiftUI

struct HomeView: View {
    let isWide: Bool
    let showsMediaBadges: Bool
    let onNeedsServer: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.homeViewModel(), state: \.state) }) { store in
            HomeContent(store: store, isWide: isWide, showsMediaBadges: showsMediaBadges, onNeedsServer: onNeedsServer)
        }
        .denScreen()
    }
}

private struct HomeContent: View {
    let store: ViewModelStore<HomeViewModel, HomeState>
    let isWide: Bool
    let showsMediaBadges: Bool
    let onNeedsServer: () -> Void
    @State private var hasAppeared = false
    @Environment(\.theme) private var theme

    private var inset: CGFloat { isWide ? 40 : Space.xl }
    private var state: HomeState { store.state }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xxl) {
                VStack(alignment: .leading, spacing: Space.l) {
                    if !isWide { Wordmark() }
                    greeting
                }
                .padding(.horizontal, inset)
                if !state.continueWatching.isEmpty {
                    ContinueWatching(items: state.continueWatching, isWide: isWide).padding(.horizontal, inset - Space.xxs)
                }
                if !state.nextUp.isEmpty {
                    NextUp(items: state.nextUp, inset: inset)
                }
                if !state.recentlyAdded.isEmpty {
                    RecentlyAdded(items: state.recentlyAdded, inset: inset, showsMediaBadges: showsMediaBadges)
                }
                ForEach(state.servers, id: \.sourceIdValue) { server in
                    ServerShelf(server: server, inset: inset)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, Space.xs)
        }
        .refreshable { refresh() }
        .onAppear {
            if hasAppeared { refresh() }
            hasAppeared = true
            if !state.hasServers { onNeedsServer() }
        }
        .onChange(of: state.hasServers) { _, hasServers in if !hasServers { onNeedsServer() } }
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

    private var columns: [GridItem] {
        [GridItem(.adaptive(minimum: 170), spacing: 14, alignment: .top)]
    }

    var body: some View {
        VStack(spacing: 14) {
            if let hero = items.first {
                NavigationLink(value: Route(playing: hero)) {
                    ResumeHero(item: hero, ratio: isWide ? 21 / 9 : wideRatio)
                }
                .buttonStyle(.plain)
            }
            LazyVGrid(columns: columns, spacing: 14) {
                ForEach(items.dropFirst(), id: \.listId) { item in
                    NavigationLink(value: Route(playing: item)) { ResumeCard(item: item) }
                        .buttonStyle(.plain)
                }
            }
        }
    }
}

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

private struct RecentlyAdded: View {
    let items: [MediaItem]
    let inset: CGFloat
    let showsMediaBadges: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            SectionHeader(text: "Recently added").padding(.horizontal, inset)
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(alignment: .top, spacing: Space.s) {
                    ForEach(items, id: \.listId) { item in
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

private struct ServerShelf: View {
    let server: ServerSection
    let inset: CGFloat
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            SectionHeader(text: server.name).padding(.horizontal, inset)
            if let error = server.error {
                Text(error.userMessage).textStyle(.secondary).foregroundStyle(theme.colors.accent).padding(.horizontal, inset)
            }
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(spacing: Space.s) {
                    ForEach(server.libraries, id: \.idValue) { library in
                        NavigationLink(value: Route.browse(sourceId: library.sourceIdValue, parentId: library.idValue, title: library.name)) {
                            LibraryCard(library: library)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, inset - Space.xxs)
                .padding(.top, Space.s)
                .padding(.bottom, Space.xl)
            }
        }
    }
}

private struct LibraryCard: View {
    let library: Library

    var body: some View {
        Artwork(imageUrl: library.imageUrl, aspectRatio: wideRatio, radius: Radius.l)
            .frame(width: 260)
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
