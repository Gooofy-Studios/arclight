import Shared
import SwiftUI

struct HomeLayoutView: View {
    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.homeLayoutViewModel(), state: \.state) }) { store in
            HomeLayoutList(store: store)
        }
        .denScreen()
    }
}

private struct HomeLayoutList: View {
    let store: ViewModelStore<HomeLayoutViewModel, HomeLayoutState>
    @State private var dragging: String?
    @Environment(\.theme) private var theme
    @Environment(\.windowLayout) private var layout

    private var rows: [HomeLayoutRow] { store.state.rows }

    var body: some View {
        SettingsPage(title: "Home screen") {
            Text("Drag to reorder. Turn off what you don't need.")
                .textStyle(.body)
                .foregroundStyle(theme.colors.muted)
                .padding(.horizontal, Space.xl - Space.l)
                .padding(.top, -Space.s)
            ListCard {
                NavigationLink(value: Route.addHomeRow) {
                    ListRow("Add a row", icon: .plus, subtitle: "A genre, collection, playlist or filter")
                }
                .buttonStyle(.plain)
            }
            if store.state.isLoading {
                ProgressView().frame(maxWidth: .infinity)
            } else if layout.isTablet {
                LazyVGrid(columns: [GridItem(.adaptive(minimum: layoutCardMinWidth), spacing: Space.m)], spacing: Space.m) {
                    ForEach(Array(rows.enumerated()), id: \.element.id) { index, row in
                        ListCard { layoutRow(row, at: index) }
                    }
                }
            } else {
                ListCard {
                    ForEach(Array(rows.enumerated()), id: \.element.id) { index, row in
                        if index > 0 { ListDivider() }
                        layoutRow(row, at: index)
                    }
                }
            }
        }
        .animation(.snappy, value: rows.map(\.id))
    }

    private func layoutRow(_ row: HomeLayoutRow, at index: Int) -> some View {
        LayoutRow(row: row, index: index, send: send)
            .opacity(dragging == row.id ? 0.4 : 1)
            .onDrag {
                dragging = row.id
                return NSItemProvider(object: row.id as NSString)
            } preview: {
                Text(row.title).textStyle(.bodyStrong).padding(Space.s)
            }
            .onDrop(of: [.text], delegate: RowDropDelegate(targetId: row.id, rows: rows, dragging: $dragging, send: send))
    }

    private func send(_ action: HomeLayoutAction) {
        store.viewModel.onAction(action: action)
    }
}

private struct RowDropDelegate: DropDelegate {
    let targetId: String
    let rows: [HomeLayoutRow]
    @Binding var dragging: String?
    let send: (HomeLayoutAction) -> Void

    func dropEntered(info: DropInfo) {
        guard let dragging, dragging != targetId,
              let from = rows.firstIndex(where: { $0.id == dragging }),
              let to = rows.firstIndex(where: { $0.id == targetId }) else { return }
        send(HomeLayoutActionMove(from: Int32(from), to: Int32(to)))
    }

    func dropUpdated(info: DropInfo) -> DropProposal? {
        DropProposal(operation: .move)
    }

    func performDrop(info: DropInfo) -> Bool {
        dragging = nil
        return true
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
            leading: {
                HStack(spacing: Space.s) {
                    IconImage(.grip, size: 20).foregroundStyle(theme.colors.muted)
                    Text("\(index + 1)")
                        .textStyle(.caption)
                        .foregroundStyle(row.shown ? theme.colors.onAccent : theme.colors.muted)
                        .frame(width: 24, height: 24)
                        .background(row.shown ? theme.colors.accent : theme.colors.raised, in: Circle())
                }
            },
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
        .contentShape(.rect)
    }

    private var shown: Binding<Bool> {
        Binding(get: { row.shown }, set: { send(HomeLayoutActionSetShown(index: Int32(index), shown: $0)) })
    }
}

private let layoutCardMinWidth: CGFloat = 300
