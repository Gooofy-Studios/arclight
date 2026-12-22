import Shared
import SwiftUI

struct PinView: View {
    let profileId: String
    let onUnlocked: () -> Void
    let onClose: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.pinViewModel(profileId: profileId), state: \.state) }) { store in
            PinContent(store: store, onClose: onClose)
                .task {
                    for await effect in store.viewModel.effects where effect is PinEffectUnlocked {
                        onUnlocked()
                    }
                }
        }
        .denScreen()
    }
}

private struct PinContent: View {
    let store: ViewModelStore<PinViewModel, PinState>
    let onClose: () -> Void
    @Environment(\.theme) private var theme

    private var state: PinState { store.state }

    var body: some View {
        VStack(spacing: Space.l) {
            CircleButton(icon: .back, label: "Back", action: state.isResetting ? { send(PinActionCancelReset.shared) } : onClose)
                .frame(maxWidth: .infinity, alignment: .leading)
            ProfileFace(initial: state.profile.initial, avatar: state.profile.avatar)
            if state.isResetting, let user = state.resetUser {
                passwordReset(user)
            } else {
                pinEntry
            }
            Spacer()
        }
        .padding(.horizontal, Space.xl)
        .padding(.top, Space.xs)
    }

    private var pinEntry: some View {
        VStack(spacing: Space.xl) {
            Text("Enter \(state.profile.name)'s PIN").textStyle(.title).multilineTextAlignment(.center)
            PinPad(digits: state.digits, onDigit: { send(PinActionDigit(digit: $0)) }, onDelete: { send(PinActionDelete.shared) })
            Text(state.isWrong ? "Wrong PIN. Try again." : " ").textStyle(.secondary).foregroundStyle(theme.colors.accent)
            if state.canReset {
                Button("Forgot PIN?") { send(PinActionForgot.shared) }
                    .textStyle(.bodyStrong)
                    .foregroundStyle(theme.colors.accent)
            }
        }
    }

    private func passwordReset(_ user: ServerUser) -> some View {
        VStack(alignment: .leading, spacing: Space.l) {
            Text("Forgot PIN").textStyle(.title).frame(maxWidth: .infinity)
            Text(PinResetCopy.shared.message(profileName: state.profile.name, user: user))
                .textStyle(.body)
                .foregroundStyle(theme.colors.muted)
            ArclightTextField(label: PinResetCopy.shared.label(user: user), text: password, isSecret: true)
                .keyboardType(user.usesPin ? .numberPad : .default)
            if state.isPasswordWrong {
                Text(PinResetCopy.shared.wrong(user: user)).textStyle(.secondary).foregroundStyle(theme.colors.accent)
            }
            Button("Turn off PIN") { send(PinActionSubmitPassword.shared) }
                .buttonStyle(ArclightButtonStyle())
                .disabled(state.password.isEmpty || state.isChecking)
        }
    }

    private var password: Binding<String> {
        Binding(get: { state.password }, set: { send(PinActionPasswordChanged(value: $0)) })
    }

    private func send(_ action: PinAction) {
        store.viewModel.onAction(action: action)
    }
}
