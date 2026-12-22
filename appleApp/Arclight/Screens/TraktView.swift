import AuthenticationServices
import Shared
import SwiftUI

typealias TraktStore = ViewModelStore<TraktViewModel, TraktState>

struct TraktView: View {
    let pro: ProStore

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.traktViewModel(), state: \.state) }) { store in
            SettingsPage(title: TraktCopy.shared.TITLE) {
                if store.state.isConnected {
                    ConnectedTrakt(store: store, pro: pro)
                } else {
                    DisconnectedTrakt(store: store, pro: pro)
                }
                TraktDetails()
            }
            .traktSignIn(store)
        }
    }
}

private struct DisconnectedTrakt: View {
    let store: TraktStore
    let pro: ProStore

    var body: some View {
        VStack(alignment: .leading, spacing: Space.l) {
            TraktMessage(text: store.state.isAvailable ? TraktCopy.shared.SUMMARY : TraktCopy.shared.UNAVAILABLE)
            if store.state.isAvailable {
                ConnectButton(title: TraktCopy.shared.CONNECT, store: store, pro: pro)
            }
        }
    }
}

private struct ConnectedTrakt: View {
    let store: TraktStore
    let pro: ProStore

    var body: some View {
        if store.state.needsReconnect {
            ConnectButton(title: TraktCopy.shared.RECONNECT, store: store, pro: pro)
        }
        SettingsGroup(header: TraktCopy.shared.ACCOUNT_HEADER) {
            ListRow(
                title: store.state.username ?? "",
                subtitle: store.state.statusLabel(isPro: pro.state.isPro),
                showsChevron: false,
                leading: { IconTile(icon: .trakt) },
                trailing: { EmptyView() }
            )
            ListDivider()
            DisconnectRow(store: store)
        }
    }
}

private struct ConnectButton: View {
    let title: String
    let store: TraktStore
    let pro: ProStore
    @Environment(\.openPaywall) private var openPaywall

    var body: some View {
        VStack(alignment: .leading, spacing: Space.l) {
            Button(store.state.isConnecting ? TraktCopy.shared.CONNECTING : title, action: connect)
                .buttonStyle(ArclightButtonStyle())
                .disabled(store.state.isConnecting)
            if let error = store.state.error {
                TraktMessage(text: error.text, isError: true)
            }
        }
    }

    private func connect() {
        guard pro.state.isPro else { return openPaywall() }
        store.viewModel.onAction(action: TraktActionConnect.shared)
    }
}

private struct DisconnectRow: View {
    let store: TraktStore
    @State private var confirms = false

    var body: some View {
        DangerRow(title: TraktCopy.shared.DISCONNECT) { confirms = true }
            .denDialog(isPresented: $confirms) {
                DenDialog(
                    icon: .trakt,
                    title: TraktCopy.shared.DISCONNECT_TITLE,
                    message: TraktCopy.shared.DISCONNECT_NOTE,
                    confirm: TraktCopy.shared.DISCONNECT,
                    onConfirm: {
                        confirms = false
                        store.viewModel.onAction(action: TraktActionDisconnect.shared)
                    },
                    onCancel: { confirms = false }
                )
            }
    }
}

private struct TraktDetails: View {
    var body: some View {
        SettingsGroup(header: TraktCopy.shared.HISTORY_HEADER, footer: TraktCopy.shared.NOTES) {
            detail(TraktCopy.shared.SENT, TraktCopy.shared.SENT_DETAIL, icon: .check)
            ListDivider()
            detail(TraktCopy.shared.RECEIVED, TraktCopy.shared.RECEIVED_DETAIL, icon: .trakt)
            ListDivider()
            detail(TraktCopy.shared.UNWATCHED, TraktCopy.shared.UNWATCHED_DETAIL, icon: .x)
            ListDivider()
            detail(TraktCopy.shared.LISTS, TraktCopy.shared.LISTS_DETAIL, icon: .layout)
        }
        TraktMessage(text: TraktCopy.shared.ATTRIBUTION)
    }

    private func detail(_ title: String, _ subtitle: String, icon: ArclightIcon) -> some View {
        ListRow(title: title, subtitle: subtitle, showsChevron: false, leading: { IconTile(icon: icon) }, trailing: { EmptyView() })
    }
}

private struct TraktMessage: View {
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

private extension View {
    func traktSignIn(_ store: TraktStore) -> some View {
        modifier(TraktSignInPresenter(store: store))
    }
}

private struct TraktSignInPresenter: ViewModifier {
    let store: TraktStore
    @Environment(\.webAuthenticationSession) private var webAuthenticationSession
    @State private var signInURL: URL?

    func body(content: Content) -> some View {
        content
            .task {
                for await effect in store.viewModel.effects {
                    switch onEnum(of: effect) {
                    case .openSignIn(let signIn): signInURL = URL(string: signIn.url)
                    }
                }
            }
            .task(id: signInURL) {
                if let signInURL { await openSignIn(signInURL) }
            }
    }

    private func openSignIn(_ url: URL) async {
        let returnURL = URL(string: TraktApp.companion.REDIRECT_URI)!
        do {
            let result = try await webAuthenticationSession.authenticate(
                using: url,
                callback: .https(host: returnURL.host()!, path: returnURL.path()),
                additionalHeaderFields: [:]
            )
            store.viewModel.onAction(action: TraktActionReturned(url: result.absoluteString))
        } catch let error as ASWebAuthenticationSessionError where error.isUserCancellation {
            store.viewModel.onAction(action: TraktActionSignInCancelled.shared)
        } catch {
            store.viewModel.onAction(action: TraktActionSignInFailed.shared)
        }
    }
}

private extension ASWebAuthenticationSessionError {
    var isUserCancellation: Bool {
        code == .canceledLogin && errorUserInfo[NSLocalizedFailureReasonErrorKey] == nil
    }
}
