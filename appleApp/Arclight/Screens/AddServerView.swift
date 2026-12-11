import Shared
import SwiftUI

struct AddServerView: View {
    let onServerAdded: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.addServerViewModel(), state: \.state) }) { store in
            AddServerForm(store: store, onServerAdded: onServerAdded)
        }
    }
}

private struct AddServerForm: View {
    let store: ViewModelStore<AddServerViewModel, AddServerState>
    let onServerAdded: () -> Void

    var body: some View {
        Form {
            Section("Emby server") {
                TextField("Server address", text: binding(\.serverUrl) { AddServerActionServerUrlChanged(value: $0) }, prompt: Text("192.168.1.10:8096"))
                    .keyboardType(.URL)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                TextField("Username", text: binding(\.username) { AddServerActionUsernameChanged(value: $0) })
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                SecureField("Password", text: binding(\.password) { AddServerActionPasswordChanged(value: $0) })
            }
            if let error = store.state.error {
                Text(error.userMessage).foregroundStyle(.red)
            }
            Button {
                store.viewModel.onAction(action: AddServerActionSubmit.shared)
            } label: {
                if store.state.isSubmitting { ProgressView() } else { Text("Connect") }
            }
            .disabled(!store.state.canSubmit)
        }
        .navigationTitle("Add server")
        .task {
            for await effect in store.viewModel.effects where effect is AddServerEffectServerAdded {
                onServerAdded()
            }
        }
    }

    private func binding(_ value: KeyPath<AddServerState, String>, action: @escaping (String) -> AddServerAction) -> Binding<String> {
        Binding(get: { store.viewModel.state.value[keyPath: value] }, set: { store.viewModel.onAction(action: action($0)) })
    }
}
