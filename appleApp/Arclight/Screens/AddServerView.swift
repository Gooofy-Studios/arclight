import Shared
import SwiftUI

struct AddServerView: View {
    let isOnboarding: Bool
    let onFinished: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.addServerViewModel(), state: \.state) }) { store in
            AddServerForm(store: store, isOnboarding: isOnboarding, onFinished: onFinished)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { DenBackground() }
    }
}

private struct AddServerForm: View {
    let store: ViewModelStore<AddServerViewModel, AddServerState>
    let isOnboarding: Bool
    let onFinished: () -> Void
    @Environment(\.theme) private var theme

    private var state: AddServerState { store.state }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                if !isOnboarding {
                    CircleButton(icon: .x, label: "Close", action: onFinished)
                }
                AppTile()
                Text("Connect your media server").textStyle(.largeTitle).padding(.top, Space.s)
                Text("Arclight plays from the Emby server you already have. Enter its address and your account.")
                    .textStyle(.body)
                    .foregroundStyle(theme.colors.muted)
                    .padding(.bottom, Space.s)
                DiscoveredServers(isSearching: store.state.isSearching, servers: store.state.discovered) { server in
                    store.viewModel.onAction(action: AddServerActionChooseDiscovered(server: server))
                }
                ServerAddressFields(
                    address: state.address,
                    onSchemeChange: { send(AddServerActionSchemeChanged(scheme: $0)) },
                    onHostChange: { send(AddServerActionHostChanged(value: $0)) },
                    onPathChange: { send(AddServerActionPathChanged(value: $0)) }
                )
                if !state.users.isEmpty {
                    ServerUsers(users: state.users) { store.viewModel.onAction(action: AddServerActionPickUser(user: $0)) }
                }
                ArclightTextField(label: "Username", text: binding(\.username) { AddServerActionUsernameChanged(value: $0) }, placeholder: "Leave empty to pick from a list")
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                ArclightTextField(label: "Password", text: binding(\.password) { AddServerActionPasswordChanged(value: $0) }, placeholder: "Optional", isSecret: true)
                if let error = state.error {
                    Text(error.userMessage).textStyle(.secondary).foregroundStyle(theme.colors.accent)
                }
                Button {
                    store.viewModel.onAction(action: AddServerActionSubmit.shared)
                } label: {
                    if store.state.isSubmitting { ProgressView().tint(theme.colors.onAccent) } else { Text("Connect") }
                }
                .buttonStyle(ArclightButtonStyle())
                .disabled(!store.state.canSubmit || store.state.isSubmitting)
                .padding(.top, Space.xs)
            }
            .frame(maxWidth: 520)
            .padding(.horizontal, Space.xl + 2)
            .padding(.vertical, Space.xl)
            .frame(maxWidth: .infinity)
        }
        .task {
            for await effect in store.viewModel.effects where effect is AddServerEffectServerAdded {
                onFinished()
            }
        }
    }

    private func send(_ action: AddServerAction) {
        store.viewModel.onAction(action: action)
    }

    private func binding(_ value: KeyPath<AddServerState, String>, action: @escaping (String) -> AddServerAction) -> Binding<String> {
        Binding(get: { store.viewModel.state.value[keyPath: value] }, set: { store.viewModel.onAction(action: action($0)) })
    }
}

private struct ServerUsers: View {
    let users: [ServerUser]
    let onPick: (ServerUser) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            FieldLabel(text: "Who's signing in?")
            ListCard {
                ForEach(Array(users.enumerated()), id: \.offset) { index, user in
                    if index > 0 { ListDivider() }
                    Button { onPick(user) } label: {
                        ListRow(
                            title: user.name,
                            subtitle: user.hasPassword ? "Needs a password" : nil,
                            leading: { Avatar(name: user.name, size: 36) },
                            trailing: { EmptyView() }
                        )
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }
}

private struct DiscoveredServers: View {
    let isSearching: Bool
    let servers: [DiscoveredServer]
    let onChoose: (DiscoveredServer) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        if isSearching || !servers.isEmpty {
            VStack(alignment: .leading, spacing: Space.s) {
                SectionHeader(text: "On your network")
                ListCard {
                    if isSearching {
                        HStack(spacing: Space.s) {
                            ProgressView()
                            Text("Looking for servers").textStyle(.body).foregroundStyle(theme.colors.muted)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, Space.l)
                        .padding(.vertical, 14)
                    } else {
                        ForEach(Array(servers.enumerated()), id: \.offset) { index, server in
                            if index > 0 { ListDivider() }
                            Button { onChoose(server) } label: {
                                ListRow(title: server.name, subtitle: server.address, leading: { Avatar(name: server.name, size: 36) }, trailing: { EmptyView() })
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
            .padding(.bottom, Space.s)
        }
    }
}
