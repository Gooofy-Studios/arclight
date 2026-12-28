import Shared
import SwiftUI

private typealias HomeStore = ViewModelStore<HomeViewModel, HomeState>

private func makeHomeStore() -> HomeStore {
    ViewModelStore(ArclightShared.shared.homeViewModel(), state: \.state)
}

struct ServersView: View {
    let onAddServer: () -> Void

    var body: some View {
        WithViewModel(make: makeHomeStore) { home in
            WithViewModel(make: { ViewModelStore(ArclightShared.shared.accountViewModel(), state: \.state) }) { account in
                SettingsPage(title: ServersCopy.shared.TITLE, action: TitleAction(label: ServersCopy.shared.ADD, run: onAddServer)) {
                    if !home.state.servers.isEmpty {
                        SettingsGroup(footer: account.state.syncsServers ? ServersCopy.shared.SYNCED_NOTE : nil) {
                            ForEach(Array(home.state.servers.enumerated()), id: \.element.sourceIdValue) { index, server in
                                if index > 0 { ListDivider() }
                                ServerRow(server: server)
                            }
                        }
                    }
                    UnifiedLibraryGroup(servers: home.state.servers)
                }
            }
        }
    }
}

private struct UnifiedLibraryGroup: View {
    let servers: [ServerSection]
    @State private var picksArtworkServer = false

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.unifiedLibraryViewModel(), state: \.state) }) { store in
            SettingsGroup(header: ServersCopy.shared.UNIFIED_LIBRARY) {
                ToggleRow(title: ServersCopy.shared.MERGE_TITLES, subtitle: ServersCopy.shared.MERGE_TITLES_NOTE, icon: .layout, isOn: Binding(
                    get: { store.state.mergesTitles },
                    set: { store.viewModel.onAction(action: UnifiedLibraryActionSetMergesTitles(merges: $0)) }
                ))
                ListDivider()
                ToggleRow(title: ServersCopy.shared.BEST_VERSION, subtitle: ServersCopy.shared.BEST_VERSION_NOTE, icon: .sparkle, isOn: Binding(
                    get: { store.state.picksBestVersion },
                    set: { store.viewModel.onAction(action: UnifiedLibraryActionSetPicksBestVersion(picks: $0)) }
                ))
                ListDivider()
                ToggleRow(title: ServersCopy.shared.SEPARATE_LIBRARIES, subtitle: ServersCopy.shared.SEPARATE_LIBRARIES_NOTE, icon: .lib, isOn: Binding(
                    get: { store.state.separatesLibraries },
                    set: { store.viewModel.onAction(action: UnifiedLibraryActionSetSeparatesLibraries(separates: $0)) }
                ))
                let options = store.state.artworkServerOptions(servers: servers)
                if let selected = options.first(where: \.isSelected) {
                    ListDivider()
                    Button { picksArtworkServer = true } label: {
                        ListRow(ServersCopy.shared.ARTWORK, icon: .film, subtitle: ServersCopy.shared.ARTWORK_NOTE, value: selected.name)
                    }
                    .buttonStyle(.plain)
                    .bottomSheet(isPresented: $picksArtworkServer) {
                        PickerSheet(
                            title: ServersCopy.shared.ARTWORK,
                            options: options.map { PickerOption(title: $0.name, isSelected: $0.isSelected) }
                        ) { index in
                            store.viewModel.onAction(action: UnifiedLibraryActionSetArtworkServer(sourceId: options[index].sourceId))
                            picksArtworkServer = false
                        }
                    }
                }
            }
        }
    }
}

private struct ServerRow: View {
    let server: ServerSection

    var body: some View {
        NavigationLink(value: Route.server(sourceId: server.sourceIdValue)) {
            ListRow(title: server.name, subtitle: server.summary, showsChevron: true) {
                ServerLogo(kind: server.kind)
            } trailing: {
                if !server.isConnecting { StatusDot(isHealthy: server.error == nil) }
            }
        }
        .buttonStyle(.plain)
    }
}

struct ServerView: View {
    let sourceId: String

    var body: some View {
        WithViewModel(make: makeHomeStore) { home in
            WithViewModel(make: { ViewModelStore(ArclightShared.shared.serverSettingsViewModel(sourceId: sourceId), state: \.state) }) { settings in
                if let server = home.state.servers.first(where: { $0.sourceIdValue == settings.state.sourceId }) {
                    ServerSettings(server: server, settings: settings) {
                        home.viewModel.onAction(action: HomeActionRemoveServer(sourceId: server.sourceId))
                    }
                }
            }
        }
    }
}

private typealias SettingsStore = ViewModelStore<ServerSettingsViewModel, ServerSettingsState>

private struct ServerSettings: View {
    let server: ServerSection
    let settings: SettingsStore
    let onRemove: () -> Void
    @State private var confirmsRemove = false
    @State private var addressToRemove: String?
    @Environment(\.dismiss) private var dismiss
    @Environment(\.theme) private var theme

    private var state: ServerSettingsState { settings.state }

    var body: some View {
        SettingsPage(title: server.name, isInline: true) {
            SettingsGroup {
                ListRow(title: ServersCopy.shared.NAME, value: server.name, showsChevron: false, leading: { EmptyView() }, trailing: { EmptyView() })
                ListDivider()
                Button { send(ServerSettingsActionOpenUsers.shared) } label: {
                    ListRow(title: ServersCopy.shared.SIGNED_IN_AS, value: state.username, leading: { EmptyView() }, trailing: { EmptyView() })
                }
                .buttonStyle(.plain)
            }
            SettingsGroup(header: ServersCopy.shared.ADDRESSES, footer: ServersCopy.shared.ADDRESSES_NOTE) {
                ForEach(state.addresses, id: \.url) { address in
                    ListRow(title: address.isHome ? ServersCopy.shared.AT_HOME : ServersCopy.shared.AWAY, subtitle: address.url, showsChevron: false, leading: { EmptyView() }, trailing: {
                        if address.isCurrent, !server.isConnecting { StatusDot(isHealthy: server.error == nil) }
                        if state.canRemoveAddresses {
                            CircleButton(icon: .trash, label: ServersCopy.shared.REMOVE_ADDRESS, size: 36, container: theme.colors.raised, tint: theme.colors.muted) {
                                addressToRemove = address.url
                            }
                        }
                    })
                    ListDivider()
                }
                Button { send(ServerSettingsActionOpenAddAddress.shared) } label: {
                    ListRow(title: ServersCopy.shared.ADD_ADDRESS, showsChevron: false, leading: { IconTile(icon: .plus) }, trailing: { EmptyView() })
                }
                .buttonStyle(.plain)
            }
            if !server.libraries.isEmpty {
                SettingsGroup(header: ServersCopy.shared.LIBRARIES) {
                    ForEach(Array(server.libraries.enumerated()), id: \.offset) { index, library in
                        if index > 0 { ListDivider() }
                        ListRow(title: library.name, showsChevron: false, leading: { EmptyView() }, trailing: { EmptyView() })
                    }
                }
            }
            SettingsGroup {
                DangerRow(title: ServersCopy.shared.REMOVE) { confirmsRemove = true }
            }
        }
        .denDialog(isPresented: $confirmsRemove) {
            DenDialog(
                icon: .trash,
                title: ServersCopy.shared.removeTitle(name: server.name),
                message: ServersCopy.shared.REMOVE_MESSAGE,
                confirm: ServersCopy.shared.REMOVE_CONFIRM,
                onConfirm: {
                    confirmsRemove = false
                    onRemove()
                    dismiss()
                },
                onCancel: { confirmsRemove = false }
            )
        }
        .denDialog(isPresented: Binding(get: { addressToRemove != nil }, set: { if !$0 { addressToRemove = nil } })) {
            if let url = addressToRemove {
                DenDialog(
                    icon: .trash,
                    title: ServersCopy.shared.REMOVE_ADDRESS_TITLE,
                    message: ServersCopy.shared.removeAddressMessage(url: url),
                    confirm: ServersCopy.shared.REMOVE_CONFIRM,
                    onConfirm: {
                        addressToRemove = nil
                        send(ServerSettingsActionRemoveAddress(url: url))
                    },
                    onCancel: { addressToRemove = nil }
                )
            }
        }
        .sheet(isPresented: Binding(get: { state.userStep != nil }, set: { if !$0 { send(ServerSettingsActionCloseUsers.shared) } })) {
            if let step = state.userStep { UserStepSheet(serverName: server.name, step: step, send: send) }
        }
        .sheet(isPresented: Binding(get: { state.addressStep != nil }, set: { if !$0 { send(ServerSettingsActionCloseAddress.shared) } })) {
            if let step = state.addressStep { AddressStepSheet(step: step, send: send) }
        }
    }

    private func send(_ action: ServerSettingsAction) {
        settings.viewModel.onAction(action: action)
    }
}

private struct UserStepSheet: View {
    let serverName: String
    let step: UserStep
    let send: (ServerSettingsAction) -> Void

    var body: some View {
        StepSheet(onClose: { send(ServerSettingsActionCloseUsers.shared) }) {
            StepHeader(title: serverName, message: ServersCopy.shared.USERS_MESSAGE)
            if step.isLoading {
                LoadingDial()
            } else {
                ServerUserList(users: step.users, chosen: step.marked, onChoose: { send(ServerSettingsActionChooseUser(user: $0)) })
            }
            if let chosen = step.chosen, chosen.hasPassword {
                PasswordSignIn(
                    user: chosen,
                    password: Binding(get: { step.password }, set: { send(ServerSettingsActionPasswordChanged(value: $0)) }),
                    isSigningIn: step.isSigningIn
                ) { send(ServerSettingsActionSignIn.shared) }
            }
            StepError(error: step.error)
        }
    }
}

private struct AddressStepSheet: View {
    let step: AddressStep
    let send: (ServerSettingsAction) -> Void

    var body: some View {
        StepSheet(onClose: { send(ServerSettingsActionCloseAddress.shared) }) {
            StepHeader(title: ServersCopy.shared.ADD_ADDRESS, message: ServersCopy.shared.ADD_ADDRESS_MESSAGE)
            ServerAddressFields(
                address: step.address,
                onSchemeChange: { send(ServerSettingsActionAddressSchemeChanged(scheme: $0)) },
                onHostChange: { send(ServerSettingsActionAddressHostChanged(value: $0)) },
                onPathChange: { send(ServerSettingsActionAddressPathChanged(value: $0)) }
            )
            StepError(error: step.error)
            Button(ServersCopy.shared.ADD_ADDRESS_CONFIRM) { send(ServerSettingsActionSaveAddress.shared) }
                .buttonStyle(ArclightButtonStyle(isLoading: step.isSaving))
                .disabled(!step.canSave)
        }
    }
}

private extension ServerSection {
    var summary: String {
        if let error { return error.userMessage }
        if isConnecting { return ServersCopy.shared.connecting(kind: kind) }
        return ServersCopy.shared.summary(kind: kind, libraryCount: Int32(libraries.count))
    }
}

struct ServerLogo: View {
    let kind: SourceKind
    var size: CGFloat = 38

    var body: some View {
        Image(asset).resizable().frame(width: size, height: size)
    }

    private var asset: String {
        switch kind {
        case .emby: "EmbyLogo"
        case .jellyfin: "JellyfinLogo"
        case .plex: "PlexLogo"
        }
    }
}

struct StatusDot: View {
    private static let healthy = Color(red: 0.56, green: 0.82, blue: 0.6)
    private static let warning = Color(red: 0.91, green: 0.7, blue: 0.36)

    let isHealthy: Bool

    var body: some View {
        Circle().fill(isHealthy ? Self.healthy : Self.warning).frame(width: 8, height: 8)
    }
}
