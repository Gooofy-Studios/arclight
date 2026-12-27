import Shared
import SwiftUI

struct TitleListView: View {
    let listId: String
    let title: String
    let showsMediaBadges: Bool
    @Environment(\.dismiss) private var dismiss
    @Environment(\.windowLayout) private var layout

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.titleListViewModel(listId: listId), state: \.state) }) { store in
            ScrollView {
                VStack(alignment: .leading, spacing: Space.xl) {
                    LargeTitle(text: title, detail: store.state.countLabel).padding(.horizontal, layout.inset)
                    TitleListContent(state: store.state, showsMediaBadges: showsMediaBadges)
                }
                .padding(.bottom, Space.xl)
            }
            .backBar { dismiss() }
        }
        .denScreen()
    }
}

private struct TitleListContent: View {
    let state: TitleListState
    let showsMediaBadges: Bool
    @Environment(\.windowLayout) private var layout

    var body: some View {
        if state.isLoading {
            LibraryLoading().padding(.top, LibraryLoading.pageTop)
        } else if let error = state.error {
            ErrorCard(message: error.userMessage).padding(.horizontal, Space.xl)
        } else if state.isEmpty {
            EmptyState(title: state.emptyTitle, message: state.emptyMessage)
        } else {
            LazyVGrid(columns: columns, spacing: layout.isTablet ? tabletRowSpacing : Space.xl) {
                ForEach(state.items, id: \.listId) { item in
                    ItemButton(item: item, route: Route(opening: item)) {
                        ItemPosterCard(item: item, showsMediaBadges: showsMediaBadges)
                    }
                }
            }
            .padding(.horizontal, layout.isTablet ? tabletInset : Space.l)
        }
    }

    private var columns: [GridItem] {
        [GridItem(.adaptive(minimum: layout.isTablet ? 150 : 104), spacing: layout.isTablet ? tabletGridSpacing : 12, alignment: .top)]
    }
}
