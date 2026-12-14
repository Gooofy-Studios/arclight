import Shared
import SwiftUI

struct SearchView: View {
    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.searchViewModel(), state: \.state) }) { store in
            SearchContent(store: store)
        }
        .denScreen()
    }
}

private struct SearchContent: View {
    let store: ViewModelStore<SearchViewModel, SearchState>
    @State private var query = ""
    @Environment(\.theme) private var theme

    private var state: SearchState { store.state }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                LargeTitle(text: "Search").padding(.horizontal, Space.xl).padding(.top, Space.l)
                SearchField(
                    text: $query,
                    placeholder: "Movies, shows, episodes",
                    onSubmit: { send(SearchActionSubmit.shared) },
                    onCancel: { query = "" }
                )
                .padding(.horizontal, Space.l)
                .padding(.top, Space.xl)
                if state.hasQuery { results } else { recentTerms }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .scrollDismissesKeyboard(.immediately)
        .onChange(of: query) { _, text in
            if text != state.query { send(SearchActionChangeQuery(query: text)) }
        }
    }

    @ViewBuilder private var recentTerms: some View {
        if !state.recentTerms.isEmpty {
            HStack {
                SectionHeader(text: "Recent")
                Button("Clear") { send(SearchActionClearRecent.shared) }
                    .textStyle(.bodyStrong)
                    .foregroundStyle(theme.colors.accent)
                    .buttonStyle(.plain)
            }
            .padding(.horizontal, Space.xl)
            .padding(.top, Space.xxl)
            .padding(.bottom, Space.xs)
            ForEach(state.recentTerms, id: \.self) { term in
                RecentTerm(term: term, onUse: { useRecent(term) }, onRemove: { send(SearchActionRemoveRecent(term: term)) })
            }
        }
    }

    @ViewBuilder private var results: some View {
        FilterChips(
            options: SearchFilter.allCases.map { ($0, $0.label) },
            selection: Binding(get: { state.filter }, set: { send(SearchActionChangeFilter(filter: $0)) })
        )
        .padding(.horizontal, Space.l)
        .padding(.top, Space.m)
        if let error = state.error {
            Text(error.userMessage).textStyle(.body).foregroundStyle(theme.colors.muted)
                .padding(.horizontal, Space.xl)
                .padding(.vertical, Space.xxl)
        } else if state.showsNoMatches {
            EmptyState(icon: .search, title: "No matches", message: state.noMatchesMessage).padding(.top, 72)
        } else if state.searchedQuery == nil {
            ProgressView().tint(theme.colors.accent).frame(maxWidth: .infinity).padding(.top, 72)
        } else {
            ResultGroup(title: "Movies", items: state.movies, art: .poster, onOpen: opened)
            ResultGroup(title: "Shows", items: state.shows, art: .poster, onOpen: opened)
            ResultGroup(title: "Episodes", items: state.episodes, art: .still, onOpen: opened)
        }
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

private enum ResultArt {
    case poster, still

    var ratio: CGFloat { self == .poster ? posterRatio : wideRatio }
    var width: CGFloat { self == .poster ? 64 : 136 }

    func url(_ item: MediaItem) -> String? {
        self == .poster ? item.posterUrl : item.thumbUrl ?? item.posterUrl
    }
}

private struct ResultGroup: View {
    let title: String
    let items: [MediaItem]
    let art: ResultArt
    let onOpen: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        if !items.isEmpty {
            SectionHeader(text: title)
                .padding(.horizontal, Space.xl)
                .padding(.top, Space.xxl)
                .padding(.bottom, Space.xs)
            ForEach(items, id: \.listId) { item in
                NavigationLink(value: Route(opening: item)) {
                    MediaRow(
                        title: item.title,
                        subtitle: item.searchLabel,
                        imageUrl: art.url(item),
                        imageWidth: art.width,
                        imageRatio: art.ratio,
                        titleColor: theme.colors.accent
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
