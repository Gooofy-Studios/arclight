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
                ArclightTextField(label: "Server address", text: binding(\.serverUrl) { AddServerActionServerUrlChanged(value: $0) }, placeholder: "192.168.1.20:8096")
                    .keyboardType(.URL)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                ArclightTextField(label: "Username", text: binding(\.username) { AddServerActionUsernameChanged(value: $0) })
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                ArclightTextField(label: "Password", text: binding(\.password) { AddServerActionPasswordChanged(value: $0) }, isSecret: true)
                if let error = store.state.error {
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

    private func binding(_ value: KeyPath<AddServerState, String>, action: @escaping (String) -> AddServerAction) -> Binding<String> {
        Binding(get: { store.viewModel.state.value[keyPath: value] }, set: { store.viewModel.onAction(action: action($0)) })
    }
}

private struct AppTile: View {
    @Environment(\.theme) private var theme

    var body: some View {
        ArclightMark(height: 48)
            .frame(width: 92, height: 92)
            .background(LinearGradient(colors: [theme.colors.tileTop, theme.colors.tileBottom], startPoint: .top, endPoint: .bottom), in: .rect(cornerRadius: Space.xl))
            .shadow(color: theme.colors.shadow, radius: 14, y: 10)
    }
}
