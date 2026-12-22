import Shared
import SwiftUI

struct AddServerView: View {
    let isOnboarding: Bool
    let onFinished: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.addServerViewModel(), state: \.state) }) { store in
            AddServerSteps(store: store, isOnboarding: isOnboarding, onFinished: onFinished)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { DenBackground() }
    }
}

private typealias AddServerStore = ViewModelStore<AddServerViewModel, AddServerState>

private struct AddServerSteps: View {
    let store: AddServerStore
    let isOnboarding: Bool
    let onFinished: () -> Void

    var body: some View {
        Group {
            if let kind = store.state.kind, let link = store.state.link {
                LinkAccountView(link: link, kind: kind) { store.viewModel.onAction(action: $0) }
            } else if let kind = store.state.kind {
                ConnectForm(store: store, kind: kind)
            } else {
                SourcePicker(store: store, onClose: isOnboarding ? nil : onFinished)
            }
        }
        .task {
            for await effect in store.viewModel.effects where effect is AddServerEffectServerAdded {
                onFinished()
            }
        }
    }
}

private struct SourcePicker: View {
    let store: AddServerStore
    let onClose: (() -> Void)?
    @Environment(\.theme) private var theme

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.l) {
                if let onClose {
                    CircleButton(icon: .x, label: "Close", action: onClose)
                }
                VStack(alignment: .leading, spacing: Space.xs) {
                    Text(AddServerCopy.shared.TITLE).textStyle(.largeTitle)
                    Text(AddServerCopy.shared.MESSAGE).textStyle(.body).foregroundStyle(theme.colors.muted)
                }
                DiscoveredServers(isSearching: store.state.isSearching, servers: store.state.discovered) {
                    store.viewModel.onAction(action: AddServerActionChooseDiscovered(server: $0))
                }
                LazyVGrid(columns: [GridItem(spacing: Space.m), GridItem()], spacing: Space.m) {
                    ForEach(AddServerCopy.shared.kinds, id: \.self) { kind in
                        Button { store.viewModel.onAction(action: AddServerActionChooseKind(kind: kind)) } label: { SourceTile(kind: kind) }
                            .buttonStyle(.plain)
                    }
                }
            }
            .frame(maxWidth: 520)
            .padding(.horizontal, Space.xl + 2)
            .padding(.vertical, Space.xl)
            .frame(maxWidth: .infinity)
        }
    }
}

private struct SourceTile: View {
    let kind: SourceKind
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xxs) {
            ServerLogo(kind: kind, size: 42).padding(.bottom, Space.s)
            Text(kind.label).textStyle(.bodyStrong)
            Text(kind.summary).textStyle(.caption).foregroundStyle(theme.colors.muted).lineLimit(2, reservesSpace: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(Space.l)
        .background(theme.colors.surface, in: .rect(cornerRadius: Radius.l))
        .overlay(RoundedRectangle(cornerRadius: Radius.l).stroke(theme.colors.line))
        .contentShape(.rect)
        .accessibilityElement(children: .combine)
    }
}

private struct ConnectForm: View {
    let store: AddServerStore
    let kind: SourceKind
    @Environment(\.theme) private var theme

    private var state: AddServerState { store.state }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                CircleButton(icon: .back, label: "Back") { send(AddServerActionBackToSources.shared) }
                Text(AddServerCopy.shared.connectTitle(kind: kind)).textStyle(.largeTitle).padding(.top, Space.s)
                Text(AddServerCopy.shared.connectMessage(kind: kind))
                    .textStyle(.body)
                    .foregroundStyle(theme.colors.muted)
                    .padding(.bottom, Space.s)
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
                HStack(spacing: Space.xs) {
                    if isSearching { ProgressView().controlSize(.small).tint(theme.colors.accent) }
                    Text(isSearching ? AddServerCopy.shared.SEARCHING : AddServerCopy.shared.FOUND)
                        .textStyle(.secondary)
                        .foregroundStyle(theme.colors.muted)
                }
                if !servers.isEmpty {
                    ListCard {
                        ForEach(Array(servers.enumerated()), id: \.offset) { index, server in
                            if index > 0 { ListDivider() }
                            Button { onChoose(server) } label: {
                                ListRow(title: server.name, subtitle: server.summary, showsChevron: true, leading: { ServerLogo(kind: server.kind) }, trailing: { EmptyView() })
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
        }
    }
}
