import Shared
import SwiftUI

struct StepSheet<Content: View>: View {
    let onClose: () -> Void
    @ViewBuilder let content: () -> Content

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.l) {
                CircleButton(icon: .x, label: "Close", action: onClose)
                content()
            }
            .padding(Space.xl)
        }
        .background { DenBackground() }
        .presentationDetents([.large])
    }
}

struct StepHeader: View {
    let title: String
    let message: String
    @Environment(\.theme) private var theme

    var body: some View {
        Text(title).textStyle(.title)
        Text(message).textStyle(.body).foregroundStyle(theme.colors.muted)
    }
}

struct ServerUserList<Footer: View>: View {
    let users: [ServerUser]
    let chosen: ServerUser?
    let onChoose: (ServerUser) -> Void
    @ViewBuilder let footer: () -> Footer
    @Environment(\.theme) private var theme

    var body: some View {
        ListCard {
            ForEach(Array(users.enumerated()), id: \.offset) { index, user in
                if index > 0 { ListDivider() }
                Button { onChoose(user) } label: {
                    ListRow(title: user.name, showsChevron: false, leading: {
                        ProfileFace(initial: String(user.name.prefix(1)).uppercased(), avatar: Int32(index), size: 36)
                    }, trailing: {
                        if user.id == chosen?.id { IconImage(.check, size: 18).foregroundStyle(theme.colors.accent) }
                    })
                }
                .buttonStyle(.plain)
            }
            if Footer.self != EmptyView.self && !users.isEmpty { ListDivider() }
            footer()
        }
    }
}

extension ServerUserList where Footer == EmptyView {
    init(users: [ServerUser], chosen: ServerUser?, onChoose: @escaping (ServerUser) -> Void) {
        self.init(users: users, chosen: chosen, onChoose: onChoose, footer: { EmptyView() })
    }
}

struct PasswordSignIn: View {
    let user: ServerUser
    let password: Binding<String>
    let isSigningIn: Bool
    let onSignIn: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        ArclightTextField(label: "\(user.name)'s \(user.secretName)", text: password, isSecret: true)
            .keyboardType(user.usesPin ? .numberPad : .default)
        Button(action: onSignIn) {
            if isSigningIn { ProgressView().tint(theme.colors.onAccent) } else { Text("Sign in") }
        }
        .buttonStyle(ArclightButtonStyle())
        .disabled(password.wrappedValue.isEmpty || isSigningIn)
    }
}

struct StepError: View {
    let error: AppError?
    @Environment(\.theme) private var theme

    var body: some View {
        if let error {
            Text(error.userMessage).textStyle(.secondary).foregroundStyle(theme.colors.accent)
        }
    }
}

struct ServerAddressFields: View {
    let address: ServerAddressInput
    let onSchemeChange: (ServerScheme) -> Void
    let onHostChange: (String) -> Void
    let onPathChange: (String) -> Void
    @State private var picksScheme = false

    var body: some View {
        ArclightTextField(
            label: "Server address",
            text: Binding(get: { address.host }, set: onHostChange),
            placeholder: "192.168.1.20:8096",
            prefix: FieldPrefix(label: address.scheme.label) { picksScheme = true }
        )
        .urlEntry()
        ArclightTextField(label: "Path (optional)", text: Binding(get: { address.path }, set: onPathChange), placeholder: "/media")
            .urlEntry()
            .bottomSheet(isPresented: $picksScheme) {
                let schemes = ServerAddressInput.companion.schemes
                PickerSheet(
                    title: "Protocol",
                    options: schemes.map { PickerOption(title: $0.label, subtitle: $0.detail, isSelected: $0 == address.scheme) }
                ) { index in
                    onSchemeChange(schemes[index])
                    picksScheme = false
                }
            }
    }
}

private extension View {
    func urlEntry() -> some View {
        keyboardType(.URL).textInputAutocapitalization(.never).autocorrectionDisabled()
    }
}
