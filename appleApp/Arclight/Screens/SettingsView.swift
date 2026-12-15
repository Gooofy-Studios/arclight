import Shared
import SwiftUI

let settingsMaxWidth: CGFloat = 640

struct SettingsView: View {
    let appearance: AppearanceStore
    let onAddServer: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.homeViewModel(), state: \.state) }) { store in
            SettingsList(store: store, appearance: appearance, onAddServer: onAddServer)
        }
        .denScreen()
    }
}

private struct SettingsList: View {
    let store: ViewModelStore<HomeViewModel, HomeState>
    let appearance: AppearanceStore
    let onAddServer: () -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xl) {
                LargeTitle(text: "Settings").padding(.horizontal, Space.xl - Space.l)
                VStack(alignment: .leading, spacing: Space.xs) {
                    FieldLabel(text: "Servers")
                    ListCard {
                        ForEach(store.state.servers, id: \.sourceIdValue) { server in
                            ServerRow(server: server) {
                                store.viewModel.onAction(action: HomeActionRemoveServer(sourceId: server.sourceId))
                            }
                            ListDivider()
                        }
                        Button(action: onAddServer) { ListRow("Add a server", icon: .plus) }.buttonStyle(.plain)
                    }
                }
                ListCard {
                    NavigationLink(value: Route.appearance) {
                        ListRow("Appearance", icon: .palette, value: appearance.state.theme.name)
                    }
                    .buttonStyle(.plain)
                }
                PlaybackSettingsCard()
                SubtitleStyleCard()
                EpisodeSettingsCard()
            }
            .frame(maxWidth: settingsMaxWidth, alignment: .leading)
            .padding(.horizontal, Space.l)
            .padding(.top, Space.xs)
        }
    }
}

private struct ServerRow: View {
    let server: ServerSection
    let onRemove: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        ListRow(
            title: server.name,
            subtitle: server.error?.userMessage ?? libraryCount,
            showsChevron: false,
            leading: { Avatar(name: server.name, size: 36) },
            trailing: {
                CircleButton(icon: .trash, label: "Remove \(server.name)", size: 36, container: theme.colors.raised, tint: theme.colors.muted, action: onRemove)
            }
        )
    }

    private var libraryCount: String {
        server.libraries.count == 1 ? "1 library" : "\(server.libraries.count) libraries"
    }
}
