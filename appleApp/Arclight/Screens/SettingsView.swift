import Shared
import SwiftUI

let settingsMaxWidth: CGFloat = 640

struct SettingsView: View {
    let appearance: AppearanceStore
    let pro: ProStore
    let profiles: ProfilesStore
    let onAddServer: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.homeViewModel(), state: \.state) }) { store in
            SettingsList(store: store, appearance: appearance, pro: pro, profiles: profiles, onAddServer: onAddServer)
        }
        .denScreen()
    }
}

private struct SettingsList: View {
    let store: ViewModelStore<HomeViewModel, HomeState>
    let appearance: AppearanceStore
    let pro: ProStore
    let profiles: ProfilesStore
    let onAddServer: () -> Void
    @Environment(\.openPaywall) private var openPaywall

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xl) {
                LargeTitle(text: "Settings").padding(.horizontal, Space.xl - Space.l)
                if pro.state.isAvailable {
                    ProCard(state: pro.state)
                }
                AccountCard()
                VStack(alignment: .leading, spacing: Space.xs) {
                    FieldLabel(text: "Servers")
                    ListCard {
                        ForEach(store.state.servers, id: \.sourceIdValue) { server in
                            ServerRow(server: server) {
                                store.viewModel.onAction(action: HomeActionRemoveServer(sourceId: server.sourceId))
                            }
                            ListDivider()
                        }
                        Button(action: addServer) { ListRow("Add a server", icon: .plus) }.buttonStyle(.plain)
                    }
                }
                ListCard {
                    profilesRow
                    ListDivider()
                    homeScreenRow
                    ListDivider()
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

private extension SettingsList {
    @ViewBuilder var homeScreenRow: some View {
        if pro.state.isPro {
            NavigationLink(value: Route.homeLayout) { ListRow("Home screen", icon: .layout) }.buttonStyle(.plain)
        } else {
            Button { openPaywall() } label: { ListRow("Home screen", icon: .layout) }.buttonStyle(.plain)
        }
    }

    @ViewBuilder var profilesRow: some View {
        let value = profiles.state.hasProfiles ? profiles.state.active?.name : nil
        if pro.state.isPro {
            NavigationLink(value: Route.profile(.manage)) { ListRow("Profiles", icon: .users, value: value) }.buttonStyle(.plain)
        } else {
            Button { openPaywall() } label: { ListRow("Profiles", icon: .users) }.buttonStyle(.plain)
        }
    }

    func addServer() {
        if pro.state.canAddServer(serverCount: Int32(store.state.servers.count)) { onAddServer() } else { openPaywall() }
    }
}

private struct ProCard: View {
    let state: ProState
    @State private var managesSubscription = false
    @Environment(\.openPaywall) private var openPaywall

    var body: some View {
        ListCard {
            if state.status.isActive {
                ListRow(title: PaywallCopy.shared.TITLE, value: state.settingsValue, showsChevron: false, leading: { IconTile(icon: .sparkle) }, trailing: { EmptyView() })
                if !state.status.isLifetime {
                    ListDivider()
                    Button { managesSubscription = true } label: { ListRow("Manage subscription", icon: .pencil) }.buttonStyle(.plain)
                }
            } else {
                Button(action: openPaywall.callAsFunction) {
                    ListRow("Get Arclight Pro", icon: .sparkle, subtitle: "Unlimited servers and automatic skip")
                }
                .buttonStyle(.plain)
            }
        }
        .manageSubscriptionsSheet(isPresented: $managesSubscription)
    }
}

private struct AccountCard: View {
    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.accountViewModel(), state: \.state) }) { store in
            if store.state.isAvailable {
                ListCard {
                    NavigationLink(value: Route.account) {
                        ListRow(AccountCopy.shared.TITLE, icon: .user, value: store.state.settingsValue)
                    }
                    .buttonStyle(.plain)
                }
            }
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
