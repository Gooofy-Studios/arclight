import Shared
import SwiftUI

struct SearchView: View {
    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.searchViewModel(), state: \.state) }) { store in
            SearchContent(store: store)
        }
        .denScreen(showsAmbient: true)
    }
}

private struct SearchContent: View {
    let store: ViewModelStore<SearchViewModel, SearchState>
    @State private var query = ""
    @Environment(\.theme) private var theme
    @Environment(\.windowLayout) private var layout

    private var state: SearchState { store.state }
    private var splitsResults: Bool { layout.tier >= .medium }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            LargeTitle(text: "Search").padding(.horizontal, layout.inset).padding(.top, Space.l)
            SearchField(
                text: $query,
                placeholder: "Tune to a title",
                onSubmit: { send(SearchActionSubmit.shared) },
                onCancel: { query = "" }
            )
            .frame(maxWidth: layout.isTablet ? tabletSearchWidth : .infinity)
            .padding(.horizontal, layout.isTablet ? tabletInset : Space.l)
            .padding(.top, Space.xl)
            if state.hasQuery {
                filterChips
            }
            if showsSplit, let best = state.shownBestMatch {
                splitResults(best)
            } else {
                scrolling {
                    if state.hasQuery { results } else { searchHome }
                }
                .scrollDisabled(state.hasQuery && state.showsNoMatches)
            }
        }
        .onChange(of: query) { _, text in
            if text != state.query { send(SearchActionChangeQuery(query: text)) }
        }
    }

    private var showsSplit: Bool {
        splitsResults && state.error == nil && !state.showsNoMatches && !state.isLoading
    }

    private var contentInset: CGFloat { layout.isTablet ? tabletInset - Space.xl : 0 }

    private func scrolling<Content: View>(@ViewBuilder content: () -> Content) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0, content: content)
                .padding(.horizontal, contentInset)
                .padding(.bottom, Space.xxl)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .scrollDismissesKeyboard(.immediately)
        .scrollsToTopOnTabReselect()
        .fadesTopEdge()
    }

    private func splitResults(_ best: BestMatch) -> some View {
        HStack(alignment: .top, spacing: Space.xl) {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    SectionTitle(text: "Best match")
                    BestMatchCard(match: best, onOpen: opened).padding(.horizontal, Space.l)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .scrollDismissesKeyboard(.immediately)
            .padding(.leading, contentInset)
            scrolling { resultGroups }
                .frame(maxWidth: .infinity)
        }
    }

    @ViewBuilder private var searchHome: some View {
        if !state.recentTerms.isEmpty {
            SectionTitle(text: "Recent") {
                Button("Clear") { send(SearchActionClearRecent.shared) }
                    .textStyle(.bodyStrong)
                    .foregroundStyle(theme.colors.accent)
                    .buttonStyle(.plain)
            }
            ForEach(state.recentTerms, id: \.self) { term in
                RecentTerm(term: term, onUse: { useRecent(term) }, onRemove: { send(SearchActionRemoveRecent(term: term)) })
            }
        }
        if !state.genres.isEmpty {
            SectionTitle(text: "Browse")
            GenreGrid(genres: state.genres, columns: layout.isTablet ? layout.fitColumns(minWidth: 220, spacing: Space.m) : 2).padding(.horizontal, Space.l)
        }
    }

    private var filterChips: some View {
        FilterChips(
            options: SearchFilter.allCases.map { ($0, $0.label) },
            selection: Binding(get: { state.filter }, set: { send(SearchActionChangeFilter(filter: $0)) })
        )
        .padding(.horizontal, Space.l + contentInset)
        .padding(.top, Space.m)
    }

    @ViewBuilder private var results: some View {
        if let error = state.error {
            ErrorCard(message: error.userMessage)
                .padding(.horizontal, Space.xl)
                .padding(.vertical, Space.xxl)
        } else if state.showsNoMatches {
            EmptyState(title: "No matches", message: state.noMatchesMessage).padding(.top, 72)
        } else if state.isLoading {
            SweepingDial(count: 18).frame(width: 170).frame(maxWidth: .infinity).padding(.top, 72)
        } else {
            if let best = state.shownBestMatch {
                BestMatchCard(match: best, onOpen: opened)
                    .padding(.horizontal, Space.l)
                    .padding(.top, Space.l)
            }
            resultGroups
        }
    }

    @ViewBuilder private var resultGroups: some View {
        ResultGroup(title: "Movies", hits: state.movies, art: .poster, onOpen: opened)
        ResultGroup(title: "Shows", hits: state.shows, art: .poster, onOpen: opened)
        PeopleGroup(hits: state.shownPeople, onOpen: opened)
        ResultGroup(title: "Episodes", hits: state.episodes, art: .still, onOpen: opened)
    }

    private func useRecent(_ term: String) {
        send(SearchActionUseRecent(term: term))
        query = term
    }

    private func opened() {
        send(SearchActionOpenResult.shared)
    }

    private func send(_ action: SearchAction) {
        store.viewModel.onAction(action: action)
    }
}

private struct SectionTitle<Trailing: View>: View {
    let text: String
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        HStack {
            SectionHeader(text: text)
            trailing()
        }
        .padding(.horizontal, Space.xl)
        .padding(.top, Space.xxl)
        .padding(.bottom, Space.xs)
    }
}

extension SectionTitle where Trailing == EmptyView {
    init(text: String) {
        self.init(text: text) { EmptyView() }
    }
}

private struct RecentTerm: View {
    let term: String
    let onUse: () -> Void
    let onRemove: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: Space.m) {
            Button(action: onUse) {
                HStack(spacing: Space.m) {
                    IconImage(.clock, size: 20).foregroundStyle(theme.colors.muted)
                    Text(term).textStyle(.body).lineLimit(1)
                    Spacer(minLength: 0)
                }
                .contentShape(.rect)
            }
            .buttonStyle(.plain)
            Button(action: onRemove) {
                IconImage(.x, size: 20).foregroundStyle(theme.colors.muted)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Remove \(term)")
        }
        .padding(.horizontal, Space.xl)
        .padding(.vertical, Space.s)
    }
}

private struct GenreGrid: View {
    let genres: [GenreTile]
    let columns: Int

    var body: some View {
        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: Space.m), count: columns), spacing: Space.m) {
            ForEach(genres, id: \.name) { genre in
                NavigationLink(value: Route.browse(target: genre.target, title: genre.name)) {
                    GenreCard(genre: genre)
                }
                .buttonStyle(.plain)
            }
        }
    }
}

private struct GenreCard: View {
    let genre: GenreTile

    var body: some View {
        Artwork(imageUrl: genre.imageUrl, aspectRatio: genreRatio, radius: Radius.l)
            .overlay {
                LinearGradient(colors: [.clear, .black.opacity(0.6)], startPoint: .top, endPoint: .bottom)
                    .clipShape(.rect(cornerRadius: Radius.l))
            }
            .overlay(alignment: .bottomLeading) {
                Text(genre.name)
                    .textStyle(.title)
                    .foregroundStyle(.white)
                    .lineLimit(2)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(Space.l)
            }
    }
}

private let genreRatio: CGFloat = 2.05
private let tabletSearchWidth: CGFloat = 700

private struct BestMatchCard: View {
    let match: BestMatch
    let onOpen: () -> Void
    @Environment(\.theme) private var theme

    @Environment(\.windowLayout) private var layout

    private var item: MediaItem { match.hit.item }

    var body: some View {
        NavigationLink(value: Route(opening: item)) {
            HStack(alignment: .top, spacing: Space.l) {
                Artwork(imageUrl: item.posterUrl, radius: Radius.m).frame(width: layout.isTablet ? 150 : 104).titleZoomSource(Route(opening: item))
                VStack(alignment: .leading, spacing: 0) {
                    HighlightedText(text: item.title, match: match.hit.match, color: theme.colors.text)
                        .textStyle(layout.isTablet ? .title : .section)
                        .lineLimit(2)
                        .padding(.top, 6)
                    if let detail = match.detail {
                        Text(detail).textStyle(.secondary).foregroundStyle(theme.colors.muted).padding(.top, 6)
                    }
                    if !match.badges.isEmpty {
                        Pills(labels: match.badges).padding(.top, Space.s)
                    }
                    if let target = match.playTarget {
                        NavigationLink(value: Route(playing: target)) {
                            Label { Text("Play") } icon: { IconImage(.play, size: 14) }
                                .textStyle(.button)
                                .foregroundStyle(theme.colors.onAccent)
                                .padding(.horizontal, 18)
                                .frame(height: 40)
                                .background(theme.colors.accent, in: Capsule())
                        }
                        .buttonStyle(.plain)
                        .simultaneousGesture(TapGesture().onEnded(onOpen))
                        .padding(.top, Space.m)
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(Space.m)
            .background(theme.colors.surface, in: .rect(cornerRadius: Radius.xl))
            .overlay(RoundedRectangle(cornerRadius: Radius.xl).stroke(theme.colors.line))
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .simultaneousGesture(TapGesture().onEnded(onOpen))
    }
}

private enum ResultArt {
    case poster, still

    var ratio: CGFloat { self == .poster ? posterRatio : wideRatio }
    var width: CGFloat { self == .poster ? 56 : 120 }

    func url(_ item: MediaItem) -> String? {
        self == .poster ? item.posterUrl : item.thumbUrl ?? item.posterUrl
    }
}

private struct ResultGroup: View {
    let title: String
    let hits: [SearchHit]
    let art: ResultArt
    let onOpen: () -> Void

    var body: some View {
        if !hits.isEmpty {
            SectionTitle(text: title)
            ForEach(hits, id: \.item.listId) { hit in
                NavigationLink(value: Route(opening: hit.item)) {
                    MediaRow(
                        title: hit.item.title,
                        subtitle: hit.item.searchDetail,
                        imageUrl: art.url(hit.item),
                        imageWidth: art.width,
                        imageRatio: art.ratio,
                        titleMatch: hit.match,
                        zoomRoute: Route(opening: hit.item)
                    )
                }
                .buttonStyle(.plain)
                .simultaneousGesture(TapGesture().onEnded(onOpen))
                .padding(.horizontal, Space.l)
                .padding(.vertical, 7)
            }
        }
    }
}

private struct PeopleGroup: View {
    let hits: [PersonHit]
    let onOpen: () -> Void

    var body: some View {
        if !hits.isEmpty {
            SectionTitle(text: "People")
            ForEach(hits, id: \.listId) { hit in
                NavigationLink(value: Route.person(sourceId: hit.sourceIdValue, personId: hit.person.idValue)) {
                    MediaRow(
                        title: hit.person.name,
                        subtitle: nil,
                        imageUrl: hit.person.imageUrl,
                        imageWidth: 56,
                        imageRatio: 1,
                        imageRadius: 28,
                        titleMatch: hit.match
                    )
                }
                .buttonStyle(.plain)
                .simultaneousGesture(TapGesture().onEnded(onOpen))
                .padding(.horizontal, Space.l)
                .padding(.vertical, 7)
            }
        }
    }
}

private extension PersonHit {
    var listId: String { "\(sourceIdValue)/\(person.idValue)" }
}
