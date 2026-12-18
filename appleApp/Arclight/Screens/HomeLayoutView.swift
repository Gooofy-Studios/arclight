import Shared
import SwiftUI

struct HomeLayoutView: View {
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.homeLayoutViewModel(), state: \.state) }) { store in
            HomeLayoutList(store: store, onBack: { dismiss() })
        }
        .denScreen()
    }
}

private struct HomeLayoutList: View {
    let store: ViewModelStore<HomeLayoutViewModel, HomeLayoutState>
    let onBack: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xl) {
                VStack(alignment: .leading, spacing: Space.xs) {
                    LargeTitle(text: "Home screen")
                    Text("Drag to reorder. Turn off what you don't need.").textStyle(.body).foregroundStyle(theme.colors.muted)
                }
                .padding(.horizontal, Space.xl - Space.l)
                ListCard {
                    NavigationLink(value: Route.addHomeRow) {
                        ListRow("Add a row", icon: .plus, subtitle: "A genre, collection, playlist or filter")
                    }
                    .buttonStyle(.plain)
                }
                if store.state.isLoading {
                    ProgressView().frame(maxWidth: .infinity)
                } else {
                    ListCard {
                        ForEach(Array(store.state.rows.enumerated()), id: \.offset) { index, row in
                            if index > 0 { ListDivider() }
                            LayoutRow(row: row, index: index, send: send)
                        }
                    }
                }
            }
            .frame(maxWidth: settingsMaxWidth, alignment: .leading)
            .padding(.horizontal, Space.l)
            .padding(.top, Space.xs)
        }
        .backBar(onBack: onBack)
    }

    private func send(_ action: HomeLayoutAction) {
        store.viewModel.onAction(action: action)
    }
}

private struct LayoutRow: View {
    let row: HomeLayoutRow
    let index: Int
    let send: (HomeLayoutAction) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        ListRow(
            title: row.title,
            subtitle: row.subtitle,
            showsChevron: false,
            leading: { IconImage(.grip, size: 20).foregroundStyle(theme.colors.muted) },
            trailing: {
                if row.isRemovable {
                    CircleButton(icon: .trash, label: "Remove \(row.title)", size: 36, container: theme.colors.raised, tint: theme.colors.muted) {
                        send(HomeLayoutActionRemove(index: Int32(index)))
                    }
                }
                Toggle(isOn: shown) { EmptyView() }.toggleStyle(ArclightToggleStyle()).fixedSize()
            }
        )
        .foregroundStyle(row.shown ? theme.colors.text : theme.colors.muted)
        .background(theme.colors.surface)
        .draggable(String(index)) { Text(row.title).textStyle(.bodyStrong).padding(Space.s) }
        .dropDestination(for: String.self) { items, _ in
            guard let from = items.first.flatMap(Int.init), from != index else { return false }
            send(HomeLayoutActionMove(from: Int32(from), to: Int32(index)))
            return true
        }
    }

    private var shown: Binding<Bool> {
        Binding(get: { row.shown }, set: { send(HomeLayoutActionSetShown(index: Int32(index), shown: $0)) })
    }
}
