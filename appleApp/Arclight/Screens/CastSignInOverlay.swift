import Shared
import SwiftUI

struct CastSignInOverlay: View {
    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.castSignInViewModel(), state: \.state) }) { store in
            if let request = store.state.request {
                CastSignInDialog(request: request, state: store.state) { store.viewModel.onAction(action: $0) }
                    .id(request.id)
            }
        }
    }
}

private struct CastSignInDialog: View {
    private static var width: CGFloat { 420 }

    let request: CastSignIn
    let state: CastSignInState
    let onAction: (CastSignInAction) -> Void
    @State private var password = ""
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: Space.s) {
            Text(CastSignInCopy.shared.title(request: request)).textStyle(.section)
            Text(CastSignInCopy.shared.detail(request: request)).textStyle(.secondary).foregroundStyle(theme.colors.muted)
            if request.needsPassword {
                ArclightTextField(label: CastSignInCopy.shared.secretLabel(request: request), text: $password, isSecret: true)
                    .keyboardType(request.usesPin ? .numberPad : .default)
            }
            if state.failed {
                Text(CastSignInCopy.shared.failed(request: request)).textStyle(.secondary).foregroundStyle(theme.colors.danger)
            }
            HStack(spacing: 10) {
                Button(CastSignInCopy.shared.CANCEL) { onAction(CastSignInActionCancel.shared) }
                    .buttonStyle(ArclightButtonStyle(kind: .secondary))
                Button(CastSignInCopy.shared.SIGN_IN) { onAction(CastSignInActionSignIn(password: password)) }
                    .buttonStyle(ArclightButtonStyle())
                    .disabled(state.isSigningIn)
            }
            .padding(.top, Space.xs)
        }
        .multilineTextAlignment(.center)
        .foregroundStyle(theme.colors.text)
        .padding(Space.xl)
        .frame(maxWidth: Self.width)
        .panelSurface()
        .padding(Space.m)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(.black.opacity(0.5))
    }
}
