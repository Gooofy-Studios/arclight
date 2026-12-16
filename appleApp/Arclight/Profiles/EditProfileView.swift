import Shared
import SwiftUI

struct EditProfileView: View {
    let profileId: String?
    let onFinished: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.editProfileViewModel(profileId: profileId), state: \.state) }) { store in
            EditProfileForm(store: store, onBack: onFinished)
                .task {
                    for await effect in store.viewModel.effects where effect is EditProfileEffectFinished {
                        onFinished()
                    }
                }
        }
        .denScreen()
    }
}

private struct EditProfileForm: View {
    let store: ViewModelStore<EditProfileViewModel, EditProfileState>
    let onBack: () -> Void
    @State private var confirmsDelete = false
    @Environment(\.theme) private var theme

    private var state: EditProfileState { store.state }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xl) {
                header
                faces
                ArclightTextField(label: "Name", text: Binding(get: { state.name }, set: { send(EditProfileActionNameChanged(value: $0)) }))
                servers
                restrictions
                if state.canDelete {
                    ListCard {
                        Button { confirmsDelete = true } label: {
                            Text("Delete profile").textStyle(.bodyStrong).foregroundStyle(theme.colors.danger)
                                .frame(maxWidth: .infinity).padding(.vertical, 14)
                        }
                        .buttonStyle(.plain)
                    }
                    .confirmationDialog("Delete \(state.name)?", isPresented: $confirmsDelete, titleVisibility: .visible) {
                        Button("Delete profile", role: .destructive) { send(EditProfileActionDelete.shared) }
                    } message: {
                        Text("Its servers are signed out on this device and every other one.")
                    }
                }
            }
            .frame(maxWidth: settingsMaxWidth, alignment: .leading)
            .padding(.horizontal, Space.l)
            .padding(.top, Space.xs)
            .padding(.bottom, Space.xl)
        }
        .sheet(isPresented: Binding(get: { state.link != nil }, set: { if !$0 { send(EditProfileActionCloseLink.shared) } })) {
            if let link = state.link { LinkServerSheet(step: link, send: send) }
        }
        .sheet(isPresented: Binding(get: { state.pinSetup != nil }, set: { if !$0 { send(EditProfileActionClosePin.shared) } })) {
            if let setup = state.pinSetup { PinSetupSheet(setup: setup, send: send) }
        }
    }

    private var header: some View {
        HStack {
            CircleButton(icon: .back, label: "Back", action: onBack)
            Spacer()
            Text(state.isNew ? "Add profile" : "Edit profile").textStyle(.section)
            Spacer()
            Button("Save") { send(EditProfileActionSave.shared) }
                .textStyle(.bodyStrong)
                .foregroundStyle(theme.colors.accent)
                .disabled(!state.canSave)
                .frame(minWidth: Control.iconButton)
        }
    }

    private var faces: some View {
        VStack(spacing: Space.l) {
            ProfileFace(initial: state.initial.isEmpty ? " " : state.initial, avatar: state.avatar, size: 104)
            HStack(spacing: Space.s) {
                ForEach(state.avatars.map(\.int32Value), id: \.self) { index in
                    Button { send(EditProfileActionChooseAvatar(index: index)) } label: {
                        ProfileFace(initial: "", avatar: index, size: 40)
                            .padding(3)
                            .overlay(Circle().stroke(index == state.avatar ? theme.colors.accent : .clear, lineWidth: 2))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Colour \(index + 1)")
                }
            }
        }
        .frame(maxWidth: .infinity)
    }

    private var servers: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            FieldLabel(text: "Signs in to")
            ListCard {
                ForEach(Array(state.servers.enumerated()), id: \.offset) { index, server in
                    if index > 0 { ListDivider() }
                    Button { send(EditProfileActionOpenServer(key: server.key)) } label: {
                        ListRow(server.name, icon: .server, value: server.user ?? "Not linked")
                    }
                    .buttonStyle(.plain)
                }
            }
            Text("Each profile keeps its own watch history on the server.")
                .textStyle(.secondary)
                .foregroundStyle(theme.colors.muted)
                .padding(.horizontal, Space.l)
        }
    }

    private var restrictions: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            FieldLabel(text: "Restrictions")
            ListCard {
                toggleRow("Kid profile", subtitle: "Simpler home screen, no settings", isOn: state.isKid) { send(EditProfileActionSetKid(isKid: $0)) }
                if state.isKid {
                    ListDivider()
                    Menu {
                        ForEach(state.ratings, id: \.self) { rating in
                            CheckedMenuButton(title: "Up to \(rating.label)", isSelected: rating == state.maxRating) {
                                send(EditProfileActionChooseRating(rating: rating))
                            }
                        }
                    } label: {
                        ListRow(title: "Allowed ratings", value: "Up to \(state.maxRating.label)", leading: { EmptyView() }, trailing: { EmptyView() })
                    }
                    .buttonStyle(.plain)
                }
                ListDivider()
                toggleRow("Require a PIN", subtitle: nil, isOn: state.requiresPin) { send(EditProfileActionSetRequiresPin(requires: $0)) }
            }
        }
    }

    private func toggleRow(_ title: String, subtitle: String?, isOn: Bool, onChange: @escaping (Bool) -> Void) -> some View {
        ListRow(title: title, subtitle: subtitle, showsChevron: false, leading: { EmptyView() }, trailing: {
            Toggle(isOn: Binding(get: { isOn }, set: onChange)) { EmptyView() }.toggleStyle(ArclightToggleStyle()).fixedSize()
        })
    }

    private func send(_ action: EditProfileAction) {
        store.viewModel.onAction(action: action)
    }
}

private struct LinkServerSheet: View {
    let step: LinkStep
    let send: (EditProfileAction) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.l) {
                CircleButton(icon: .x, label: "Close") { send(EditProfileActionCloseLink.shared) }
                Text(step.server.name).textStyle(.title)
                Text("Pick the server user this profile watches as.").textStyle(.body).foregroundStyle(theme.colors.muted)
                if step.isLoading {
                    ProgressView().frame(maxWidth: .infinity)
                } else {
                    users
                }
                if let chosen = step.chosen, chosen.hasPassword {
                    ArclightTextField(label: "\(chosen.name)'s password", text: Binding(get: { step.password }, set: { send(EditProfileActionPasswordChanged(value: $0)) }), isSecret: true)
                    Button {
                        send(EditProfileActionSignIn.shared)
                    } label: {
                        if step.isSigningIn { ProgressView().tint(theme.colors.onAccent) } else { Text("Sign in") }
                    }
                    .buttonStyle(ArclightButtonStyle())
                    .disabled(step.password.isEmpty || step.isSigningIn)
                }
                if let error = step.error {
                    Text(error.userMessage).textStyle(.secondary).foregroundStyle(theme.colors.accent)
                }
            }
            .padding(Space.xl)
        }
        .background { DenBackground() }
        .presentationDetents([.large])
    }

    private var users: some View {
        ListCard {
            ForEach(Array(step.users.enumerated()), id: \.offset) { index, user in
                if index > 0 { ListDivider() }
                Button { send(EditProfileActionChooseUser(user: user)) } label: {
                    ListRow(title: user.name, showsChevron: false, leading: {
                        ProfileFace(initial: String(user.name.prefix(1)).uppercased(), avatar: Int32(index), size: 36)
                    }, trailing: {
                        if user.id == step.chosen?.id { IconImage(.check, size: 18).foregroundStyle(theme.colors.accent) }
                    })
                }
                .buttonStyle(.plain)
            }
            if !step.users.isEmpty { ListDivider() }
            Button { send(EditProfileActionUnlink.shared) } label: {
                ListRow(title: "Don't use this server", subtitle: "Its libraries are hidden for this profile", showsChevron: false, leading: { EmptyView() }, trailing: { EmptyView() })
            }
            .buttonStyle(.plain)
        }
    }
}

private struct PinSetupSheet: View {
    let setup: PinSetup
    let send: (EditProfileAction) -> Void
    @Environment(\.theme) private var theme

    private var message: String {
        if setup.isMismatch { return "Those didn't match. Choose a PIN again." }
        return setup.isConfirming ? "Enter it once more to confirm." : "Choose a 4-digit PIN."
    }

    var body: some View {
        VStack(spacing: Space.xl) {
            CircleButton(icon: .x, label: "Close") { send(EditProfileActionClosePin.shared) }
                .frame(maxWidth: .infinity, alignment: .leading)
            Text(message).textStyle(.section).multilineTextAlignment(.center)
            PinPad(digits: setup.digits, onDigit: { send(EditProfileActionPinDigit(digit: $0)) }, onDelete: { send(EditProfileActionPinDelete.shared) })
            Spacer()
        }
        .padding(Space.xl)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { DenBackground() }
    }
}
