import Shared
import SwiftUI

private typealias FavoritesStore = ViewModelStore<FavoritesViewModel, FavoritesState>

struct FavoritesView: View {
    let showsMediaBadges: Bool

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.favoritesViewModel(), state: \.state) }) { store in
            FavoritesContent(store: store, showsMediaBadges: showsMediaBadges)
        }
        .denScreen()
    }
}

private struct FavoritesContent: View {
    let store: FavoritesStore
    let showsMediaBadges: Bool
    @Environment(\.dismiss) private var dismiss
    @Environment(\.theme) private var theme

    private var state: FavoritesState { store.state }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xl) {
                LargeTitle(text: "Favorites").padding(.horizontal, Space.xl)
                content
            }
            .padding(.bottom, Space.xl)
        }
        .backBar { dismiss() }
    }

    @ViewBuilder private var content: some View {
        if state.isLoading {
            ProgressView().frame(maxWidth: .infinity)
        } else if let error = state.error {
            Text(error.userMessage).textStyle(.body).foregroundStyle(theme.colors.muted).padding(.horizontal, Space.xl)
        } else if state.isEmpty {
            EmptyState(icon: .heart, title: state.emptyTitle, message: state.emptyMessage)
        } else {
            ForEach(state.sections, id: \.title) { section in
                VStack(alignment: .leading, spacing: Space.s) {
                    SectionHeader(text: section.title).padding(.horizontal, Space.xl)
                    PosterStrip(items: section.items, inset: Space.xl, showsMediaBadges: showsMediaBadges)
                }
            }
        }
    }
}
