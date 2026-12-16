import Shared
import SwiftUI

typealias AccountStore = ViewModelStore<AccountViewModel, AccountState>

struct AccountView: View {
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.accountViewModel(), state: \.state) }) { store in
            ScrollView {
                VStack(alignment: .leading, spacing: Space.xl) {
                    LargeTitle(text: AccountCopy.shared.TITLE, onBack: { dismiss() }).padding(.horizontal, Space.xl - Space.l)
                    if let account = store.state.account {
                        SignedInAccount(store: store, number: account.number)
                    } else {
                        SignedOutAccount(store: store)
                    }
                    if let error = store.state.error {
                        AccountMessage(text: error.text, isError: true)
                    }
                }
                .frame(maxWidth: settingsMaxWidth, alignment: .leading)
                .padding(.horizontal, Space.l)
                .padding(.top, Space.xs)
            }
        }
        .denScreen()
    }
}

private struct SignedOutAccount: View {
    let store: AccountStore

    var body: some View {
        VStack(alignment: .leading, spacing: Space.l) {
            AccountMessage(text: AccountCopy.shared.SIGNED_OUT_SUMMARY)
            BusyButton(title: AccountCopy.shared.CREATE, store: store, activity: .creating, kind: .primary) {
                store.viewModel.onAction(action: AccountActionCreate.shared)
            }
            ArclightTextField(
                label: AccountCopy.shared.SIGN_IN_HEADER,
                text: Binding(get: { store.state.entry }, set: { store.viewModel.onAction(action: AccountActionEntryChanged(text: $0)) }),
                placeholder: AccountCopy.shared.ENTRY_PLACEHOLDER
            )
            .keyboardType(.numberPad)
            .padding(.top, Space.s)
            BusyButton(title: AccountCopy.shared.SIGN_IN, store: store, activity: .signingIn, kind: .secondary) {
                store.viewModel.onAction(action: AccountActionSignIn.shared)
            }
            .disabled(!store.state.canSignIn)
        }
    }
}

private struct SignedInAccount: View {
    let store: AccountStore
    let number: AccountNumber
    @State private var confirmsSignOut = false
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.l) {
            VStack(alignment: .leading, spacing: Space.xs) {
                FieldLabel(text: AccountCopy.shared.NUMBER_HEADER)
                Text(number.formatted)
                    .textStyle(.title)
                    .monospacedDigit()
                    .textSelection(.enabled)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(Space.l)
                    .background(theme.colors.surface, in: RoundedRectangle(cornerRadius: Radius.l))
            }
            AccountMessage(text: store.state.isNew ? AccountCopy.shared.SAVE_NOTE : AccountCopy.shared.SIGNED_IN_NOTE)
            Button(AccountCopy.shared.COPY) { UIPasteboard.general.string = number.digits }
                .buttonStyle(ArclightButtonStyle(kind: .secondary))
            BusyButton(title: AccountCopy.shared.SIGN_OUT, store: store, activity: .signingOut, kind: .ghost) { confirmsSignOut = true }
                .confirmationDialog(AccountCopy.shared.SIGN_OUT, isPresented: $confirmsSignOut) {
                    Button(AccountCopy.shared.SIGN_OUT, role: .destructive) { store.viewModel.onAction(action: AccountActionSignOut.shared) }
                } message: {
                    Text(AccountCopy.shared.SIGN_OUT_NOTE)
                }
        }
    }
}

private struct BusyButton: View {
    let title: String
    let store: AccountStore
    let activity: AccountActivity
    let kind: ButtonKind
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(store.state.activity == activity ? store.state.buttonLabel : title)
        }
        .buttonStyle(ArclightButtonStyle(kind: kind))
        .disabled(store.state.isBusy)
    }
}

private struct AccountMessage: View {
    let text: String
    var isError = false
    @Environment(\.theme) private var theme

    var body: some View {
        Text(text)
            .textStyle(.secondary)
            .foregroundStyle(isError ? theme.colors.accent : theme.colors.muted)
            .padding(.horizontal, Space.xxs)
    }
}
