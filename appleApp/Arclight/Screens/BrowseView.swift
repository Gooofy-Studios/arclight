import Shared
import SwiftUI

struct BrowseView: View {
    let sourceId: String
    let parentId: String

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.browseViewModel(sourceId: sourceId, parentId: parentId), state: \.state) }) { store in
            PosterGrid(store: store)
        }
    }
}

private struct PosterGrid: View {
    let store: ViewModelStore<BrowseViewModel, BrowseState>

    var body: some View {
        ScrollView {
            if let error = store.state.error {
                Button(error.userMessage) { store.viewModel.onAction(action: BrowseActionRetry.shared) }
                    .foregroundStyle(.red)
            }
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 120), spacing: 12)], spacing: 16) {
                ForEach(store.state.items, id: \.idValue) { item in
                    NavigationLink(value: Route(opening: item)) { Poster(item: item) }
                        .buttonStyle(.plain)
                        .onAppear { loadMoreIfLast(item) }
                }
            }
            .padding()
        }
    }

    private func loadMoreIfLast(_ item: MediaItem) {
        if item.idValue == store.state.items.last?.idValue {
            store.viewModel.onAction(action: BrowseActionLoadMore.shared)
        }
    }
}

private struct Poster: View {
    let item: MediaItem

    var body: some View {
        VStack(alignment: .leading) {
            AsyncImage(url: item.posterUrl.flatMap(URL.init(string:))) { image in
                image.resizable().scaledToFill()
            } placeholder: {
                Rectangle().fill(.quaternary)
            }
            .aspectRatio(2 / 3, contentMode: .fit)
            .clipShape(RoundedRectangle(cornerRadius: 6))
            Text(item.title).font(.caption).lineLimit(2)
        }
    }
}
