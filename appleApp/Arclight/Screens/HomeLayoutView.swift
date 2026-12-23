import Shared
import SwiftUI

struct HomeLayoutView: View {
    let appearance: AppearanceStore
    let pro: ProStore

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.homeLayoutViewModel(), state: \.state) }) { store in
            HomeLayoutList(store: store, appearance: appearance, pro: pro)
        }
        .denScreen()
    }
}

private struct HomeLayoutList: View {
    let store: ViewModelStore<HomeLayoutViewModel, HomeLayoutState>
    let appearance: AppearanceStore
    let pro: ProStore
    @State private var dragging: String?
    @Environment(\.theme) private var theme
    @Environment(\.windowLayout) private var layout
    @Environment(\.openPaywall) private var openPaywall

    private var rows: [HomeLayoutRow] { store.state.rows }

    var body: some View {
        SettingsPage(title: "Home screen") {
            SettingsGroup {
                ToggleRow(
                    title: "Home carousel",
                    subtitle: "Featured titles at the top of Home",
                    isOn: appearanceBinding(\.showsCarousel) { AppearanceActionShowCarousel(shows: $0) }
                )
                if appearance.state.showsCarousel {
                    ListDivider()
                    ToggleRow(
                        title: "Continue watching in carousel",
                        subtitle: "Replaces the featured titles",
                        isOn: appearanceBinding(\.carouselResumes) { AppearanceActionResumeInCarousel(resumes: $0) }
                    )
                    ListDivider()
                    ToggleRow(
                        title: "Carousel color",
                        subtitle: "Tints Home with the colors of the featured title",
                        isOn: appearanceBinding(\.tintsHome) { AppearanceActionTintHome(tints: $0) }
                    )
                }
                ListDivider()
                ToggleRow(
                    title: "Show media badges",
                    subtitle: "4K and Dolby Vision on posters",
                    isOn: appearanceBinding(\.showsMediaBadges) { AppearanceActionShowMediaBadges(shows: $0) }
                )
                ListDivider()
                ToggleRow(
                    title: "Online ratings",
                    subtitle: "IMDb and Rotten Tomatoes ratings on details pages, from Trakt",
                    isOn: appearanceBinding(\.showsOnlineRatings) { AppearanceActionShowOnlineRatings(shows: $0) }
                )
            }
            if pro.state.isPro {
                rowEditor
            } else {
                ListCard {
                    Button(action: openPaywall.callAsFunction) {
                        ListRow("Edit rows", icon: .layout, subtitle: "Reorder, hide or add rows")
                    }
                    .buttonStyle(.plain)
                }
            }
        }
        .animation(.snappy, value: rows.map(\.id))
    }

    @ViewBuilder private var rowEditor: some View {
        Text("Drag to reorder. Turn off what you don't need.")
            .textStyle(.body)
            .foregroundStyle(theme.colors.muted)
            .padding(.horizontal, Space.xl - Space.l)
        ListCard {
            NavigationLink(value: Route.addHomeRow) {
                ListRow("Add a row", icon: .plus, subtitle: "A genre, collection, playlist, filter or Trakt list")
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

    private func layoutRow(_ row: HomeLayoutRow, at index: Int) -> some View {
        LayoutRow(row: row, index: index, posterOptions: store.state.posterOptions, send: send)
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

    private func appearanceBinding(_ value: KeyPath<AppearanceSettings, Bool>, action: @escaping (Bool) -> AppearanceAction) -> Binding<Bool> {
        Binding(get: { appearance.state[keyPath: value] }, set: { appearance.viewModel.onAction(action: action($0)) })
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
    let posterOptions: [RowPoster]
    let send: (HomeLayoutAction) -> Void
    @Environment(\.theme) private var theme

    private static var posterInset: CGFloat { Space.l + 20 + Space.s + 24 + Space.s }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            listRow
            if row.choosesPoster {
                posterMenu
                    .padding(.leading, Self.posterInset)
                    .padding(.top, -Space.xs)
                    .padding(.bottom, 14)
            }
        }
        .foregroundStyle(row.shown ? theme.colors.text : theme.colors.muted)
        .contentShape(.rect)
    }

    private var posterMenu: some View {
        Menu {
            ForEach(posterOptions, id: \.self) { poster in
                CheckedMenuButton(title: poster.label, isSelected: poster == row.poster) {
                    send(HomeLayoutActionSetPoster(index: Int32(index), poster: poster))
                }
            }
        } label: {
            HStack(spacing: Space.xxs) {
                Text(row.posterLabel).textStyle(.secondary)
                IconImage(.down, size: 12)
            }
            .foregroundStyle(theme.colors.accent)
        }
        .buttonStyle(.plain)
    }

    private var listRow: some View {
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
    }

    private var shown: Binding<Bool> {
        Binding(get: { row.shown }, set: { send(HomeLayoutActionSetShown(index: Int32(index), shown: $0)) })
    }
}

private let layoutCardMinWidth: CGFloat = 300
