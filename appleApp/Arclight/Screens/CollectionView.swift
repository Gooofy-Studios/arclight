import Shared
import SwiftUI

struct CollectionView: View {
    let sourceId: String
    let itemId: String
    let showsMediaBadges: Bool
    @Environment(\.dismiss) private var dismiss
    @Environment(\.theme) private var theme

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.collectionViewModel(sourceId: sourceId, itemId: itemId), state: \.state) }) { store in
            ScrollView {
                VStack(spacing: Space.l) {
                    HStack {
                        CircleButton(icon: .back, label: "Back") { dismiss() }
                        Spacer()
                    }
                    .padding(.horizontal, Space.l)
                    switch onEnum(of: store.state) {
                    case .loading: ProgressView().frame(maxWidth: .infinity).padding(.top, Space.xxl)
                    case .failed(let failed): Text(failed.error.userMessage).textStyle(.body).foregroundStyle(theme.colors.muted)
                    case .ready(let ready): CollectionContent(state: ready, showsMediaBadges: showsMediaBadges)
                    }
                }
                .padding(.top, Space.xs)
                .padding(.bottom, Space.xl)
            }
            .background(alignment: .top) { backdrop(store.state) }
        }
        .denScreen()
    }

    @ViewBuilder private func backdrop(_ state: CollectionState) -> some View {
        if let ready = state as? CollectionStateReady, let url = ready.backdropUrl {
            Artwork(imageUrl: url, aspectRatio: 3 / 4, radius: 0)
                .blur(radius: 30)
                .opacity(0.55)
                .mask(LinearGradient(colors: [.black, .clear], startPoint: .top, endPoint: .bottom))
                .ignoresSafeArea()
                .allowsHitTesting(false)
        }
    }
}

private struct CollectionContent: View {
    let state: CollectionStateReady
    let showsMediaBadges: Bool
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: Space.l) {
            PosterFan(urls: state.collagePosters).frame(height: 300)
            VStack(spacing: Space.xs) {
                Text("Collection").textStyle(.bodyStrong).foregroundStyle(theme.colors.accent)
                Text(state.collection.title).textStyle(.largeTitle).multilineTextAlignment(.center)
                HStack(spacing: Space.m) {
                    ForEach(state.facts, id: \.self) { Text($0) }
                }
                .textStyle(.body)
                .foregroundStyle(theme.colors.muted)
            }
            .padding(.horizontal, Space.xl)
            if let next = state.next, let label = state.playLabel {
                NavigationLink(value: Route(playing: next)) {
                    HStack(spacing: 10) {
                        IconImage(.play, size: 18)
                        Text(label).lineLimit(1)
                    }
                }
                .buttonStyle(ArclightButtonStyle())
                .padding(.horizontal, Space.l)
            }
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 104), spacing: 14, alignment: .top)], spacing: Space.xl) {
                ForEach(state.items, id: \.listId) { item in
                    ItemButton(item: item, route: Route(opening: item)) {
                        PosterCard(
                            title: item.title,
                            imageUrl: item.posterUrl,
                            subtitle: item.year.map { "\($0)" },
                            badge: showsMediaBadges ? item.qualityBadge : nil,
                            isWatched: item.userData.played
                        )
                    }
                }
            }
            .padding(.horizontal, Space.l)
        }
    }
}
