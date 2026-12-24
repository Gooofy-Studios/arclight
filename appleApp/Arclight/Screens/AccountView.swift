import Shared
import SwiftUI

typealias AccountStore = ViewModelStore<AccountViewModel, AccountState>

private let storeName = "App Store"
private let subscriptionsURL = URL(string: "https://apps.apple.com/account/subscriptions")!

struct AccountView: View {
    let pro: ProStore
    @State private var copies = 0

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.accountViewModel(), state: \.state) }) { store in
            AccountContent(store: store, pro: pro, onCopy: copy)
                .toast(AccountCopy.shared.COPIED, trigger: copies)
        }
    }

    private func copy(_ number: AccountNumber) {
        UIPasteboard.general.string = number.code
        copies += 1
    }
}

private struct AccountContent: View {
    let store: AccountStore
    let pro: ProStore
    let onCopy: (AccountNumber) -> Void

    var body: some View {
        if let account = store.state.account, store.state.isNew {
            NewAccountNumber(store: store, number: account.number, onCopy: onCopy)
        } else {
            SettingsPage(title: AccountCopy.shared.TITLE) {
                if let account = store.state.account {
                    SignedInAccount(store: store, pro: pro, number: account.number, onCopy: onCopy)
                } else if store.state.isAvailable {
                    SignedOutAccount(store: store, pro: pro)
                }
                if let error = store.state.error {
                    AccountMessage(text: error.text, isError: true)
                }
                ProStatusGroup(pro: pro) {
                    if store.state.account != nil {
                        SignOutRow(store: store)
                        ListDivider()
                        DeleteAccountRow(store: store, pro: pro)
                    }
                }
            }
            .switchAccountDialog(store)
        }
    }
}

extension View {
    func switchAccountDialog(_ store: AccountStore) -> some View {
        modifier(SwitchAccountDialog(store: store))
    }
}

private struct SwitchAccountDialog: ViewModifier {
    let store: AccountStore

    func body(content: Content) -> some View {
        content.denDialog(isPresented: Binding(get: { store.state.asksAboutSwitch }, set: { if !$0 { signOut() } })) {
            DenDialog(
                icon: .user,
                title: AccountCopy.shared.SWITCH_TITLE,
                message: AccountCopy.shared.SWITCH_NOTE,
                confirm: AccountCopy.shared.SWITCH_REMOVE,
                link: DialogLink(label: AccountCopy.shared.SWITCH_ADD) { answer(.addDevice) },
                onConfirm: { answer(.accountOnly) },
                onCancel: signOut
            )
        }
    }

    private func answer(_ answer: SwitchAnswer) {
        store.viewModel.onAction(action: AccountActionAnswerSwitch(answer: answer))
    }

    private func signOut() {
        store.viewModel.onAction(action: AccountActionSignOut(removesItems: false))
    }
}

private struct SignedOutAccount: View {
    let store: AccountStore
    let pro: ProStore
    @Environment(\.openPaywall) private var openPaywall

    var body: some View {
        VStack(alignment: .leading, spacing: Space.l) {
            AccountMessage(text: AccountCopy.shared.SIGNED_OUT_SUMMARY)
            BusyButton(title: AccountCopy.shared.CREATE, store: store, activity: .creating, kind: .primary) {
                if pro.state.isPro { store.viewModel.onAction(action: AccountActionCreate.shared) } else { openPaywall() }
            }
            AccountNumberForm(store: store, label: AccountCopy.shared.SIGN_IN_HEADER, kind: .secondary)
                .padding(.top, Space.s)
        }
    }
}

struct AccountNumberForm: View {
    let store: AccountStore
    let label: String
    let kind: ButtonKind
    @State private var entry = ""

    var body: some View {
        VStack(alignment: .leading, spacing: Space.l) {
            ArclightTextField(
                label: label,
                text: $entry,
                placeholder: AccountCopy.shared.ENTRY_PLACEHOLDER
            )
            .keyboardType(.asciiCapable)
            .textInputAutocapitalization(.characters)
            .autocorrectionDisabled()
            .onChange(of: entry) {
                let code = AccountNumber.companion.typed(text: entry)
                entry = AccountNumber.companion.grouped(code: code)
                store.viewModel.onAction(action: AccountActionEntryChanged(text: code))
            }
            BusyButton(title: AccountCopy.shared.SIGN_IN, store: store, activity: .signingIn, kind: kind) {
                store.viewModel.onAction(action: AccountActionSignIn.shared)
            }
            .disabled(!store.state.canSignIn)
        }
    }
}

private struct SignedInAccount: View {
    let store: AccountStore
    let pro: ProStore
    let number: AccountNumber
    let onCopy: (AccountNumber) -> Void
    @State private var showsNumber = false
    @Environment(\.openPaywall) private var openPaywall

    var body: some View {
        AccountNumberCard(header: AccountCopy.shared.NUMBER_HEADER) {
            Text(showsNumber ? number.formatted : number.masked)
        } buttons: {
            Button(showsNumber ? AccountCopy.shared.HIDE : AccountCopy.shared.SHOW) { showsNumber.toggle() }
                .buttonStyle(ArclightButtonStyle(kind: .secondary, isCompact: true))
            CopyNumberButton { onCopy(number) }
        }
        SettingsGroup(header: AccountCopy.shared.SYNC_HEADER, footer: AccountCopy.shared.SYNC_NOTE) {
            ForEach(SyncGroup.allCases, id: \.self) { group in
                if group != SyncGroup.allCases.first { ListDivider() }
                syncRow(group)
            }
        }
        SettingsGroup {
            if let progress = store.state.syncProgress {
                SyncProgressRow(progress: progress)
            } else {
                SyncNowRow {
                    guard pro.state.isPro else { return openPaywall() }
                    store.viewModel.onAction(action: AccountActionSyncNow.shared)
                }
            }
        }
    }

    private func syncRow(_ group: SyncGroup) -> some View {
        ToggleRow(title: group.title, icon: group.icon, isOn: Binding(
            get: { pro.state.isPro && store.state.syncGroups.contains(group) },
            set: { enabled in
                guard pro.state.isPro else { return openPaywall() }
                store.viewModel.onAction(action: AccountActionSetSync(group: group, enabled: enabled))
            }
        ))
    }
}

private extension SyncGroup {
    var icon: ArclightIcon {
        switch self {
        case .servers: .server
        case .trakt: .trakt
        case .home: .home
        case .appearance: .palette
        case .playback: .play
        case .subtitles: .cc
        }
    }
}

private struct SyncNowRow: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            ListRow(
                title: AccountCopy.shared.SYNC_NOW,
                subtitle: AccountCopy.shared.SYNC_NOW_DETAIL,
                showsChevron: false,
                leading: { IconTile(icon: .sync) },
                trailing: { EmptyView() }
            )
        }
        .buttonStyle(.plain)
    }
}

private struct SyncProgressRow: View {
    let progress: SyncProgress

    var body: some View {
        ListRow(title: AccountCopy.shared.SYNCING, subtitle: progress.countLabel, showsChevron: false) {
            RingLabel(text: progress.percentLabel, size: 40, progress: Double(progress.fraction))
        } trailing: {
            EmptyView()
        }
    }
}

private struct NewAccountNumber: View {
    let store: AccountStore
    let number: AccountNumber
    let onCopy: (AccountNumber) -> Void
    @Environment(\.dismiss) private var dismiss
    @Environment(\.theme) private var theme

    var body: some View {
        SettingsPage(title: AccountCopy.shared.NEW_TITLE) {
            Text(AccountCopy.shared.NEW_SUMMARY)
                .textStyle(.body)
                .foregroundStyle(theme.colors.muted)
                .padding(.horizontal, Space.xl - Space.l)
                .padding(.top, -Space.s)
            AccountNumberCard {
                Text(number.twoLines).multilineTextAlignment(.center)
            } buttons: {
                CopyNumberButton { onCopy(number) }
            }
            (Text(AccountCopy.shared.LOSS_LEAD).bold().foregroundStyle(theme.colors.accent) + Text(" " + AccountCopy.shared.lossNote(storeName: storeName)))
                .textStyle(.secondary)
                .padding(.horizontal, Space.m)
                .padding(.vertical, 14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(theme.colors.accent.opacity(0.11), in: .rect(cornerRadius: 20))
            Button(AccountCopy.shared.SAVED) { store.viewModel.onAction(action: AccountActionSavedNumber.shared) }
                .buttonStyle(ArclightButtonStyle())
                .padding(.top, Space.xxs)
        }
    }
}

private struct AccountNumberCard<Number: View, Buttons: View>: View {
    var header: String?
    @ViewBuilder let number: () -> Number
    @ViewBuilder let buttons: () -> Buttons
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: 0) {
            if let header {
                Text(header).textStyle(.secondary).foregroundStyle(theme.colors.muted).padding(.bottom, 10)
            }
            number()
                .font(.token(.title))
                .tracking(1)
                .monospacedDigit()
                .lineLimit(2)
                .minimumScaleFactor(0.7)
                .textSelection(.enabled)
            HStack(spacing: 10, content: buttons).padding(.top, Space.l)
        }
        .padding(.horizontal, Space.l)
        .padding(.vertical, Space.xl)
        .frame(maxWidth: .infinity)
        .background(theme.colors.surface, in: .rect(cornerRadius: 26))
        .overlay(RoundedRectangle(cornerRadius: 26).stroke(theme.colors.accent.opacity(0.45), lineWidth: 1.5))
    }
}

private struct CopyNumberButton: View {
    let action: () -> Void

    var body: some View {
        Button(AccountCopy.shared.COPY, action: action)
            .buttonStyle(ArclightButtonStyle(kind: .secondary, isCompact: true))
    }
}

private struct ProStatusGroup<Extra: View>: View {
    let pro: ProStore
    @ViewBuilder let extra: () -> Extra
    @State private var managesSubscription = false
    @Environment(\.openPaywall) private var openPaywall

    var body: some View {
        SettingsGroup {
            if pro.state.isAvailable {
                Button(action: open) {
                    ListRow(title: PaywallCopy.shared.TITLE, value: pro.state.settingsValue, showsChevron: !pro.state.status.isLifetime, leading: { IconTile(icon: .sparkle) }, trailing: { EmptyView() })
                }
                .buttonStyle(.plain)
                ListDivider()
            }
            extra()
        }
        .manageSubscriptionsSheet(isPresented: $managesSubscription)
    }

    private func open() {
        if pro.state.status.isLifetime { return }
        if pro.state.status.isActive { managesSubscription = true } else { openPaywall() }
    }
}

private struct SignOutRow: View {
    let store: AccountStore
    @State private var confirms = false

    var body: some View {
        DangerRow(title: AccountCopy.shared.SIGN_OUT, isLoading: store.state.activity == .signingOut) { confirms = true }
            .disabled(store.state.isBusy)
            .denDialog(isPresented: $confirms) {
                DenDialog(
                    icon: .user,
                    title: AccountCopy.shared.SIGN_OUT + "?",
                    message: AccountCopy.shared.SIGN_OUT_NOTE,
                    confirm: AccountCopy.shared.SIGN_OUT_REMOVE,
                    link: DialogLink(label: AccountCopy.shared.SIGN_OUT_KEEP) { signOut(removesItems: false) },
                    onConfirm: { signOut(removesItems: true) },
                    onCancel: { confirms = false }
                )
            }
    }

    private func signOut(removesItems: Bool) {
        confirms = false
        store.viewModel.onAction(action: AccountActionSignOut(removesItems: removesItems))
    }
}

private struct DeleteAccountRow: View {
    let store: AccountStore
    let pro: ProStore
    @State private var confirms = false
    @Environment(\.openURL) private var openURL

    private var renews: Bool { pro.state.status.renews }

    var body: some View {
        DangerRow(title: AccountCopy.shared.DELETE, isLoading: store.state.activity == .deleting) { confirms = true }
            .disabled(store.state.isBusy)
            .denDialog(isPresented: $confirms) {
                DenDialog(
                    icon: .trash,
                    title: AccountCopy.shared.DELETE + "?",
                    message: AccountCopy.shared.deleteMessage(isPro: pro.state.status.isActive, renews: renews),
                    confirm: AccountCopy.shared.DELETE_CONFIRM,
                    link: renews ? DialogLink(label: PaywallCopy.shared.MANAGE) { openURL(subscriptionsURL) } : nil,
                    onConfirm: {
                        confirms = false
                        store.viewModel.onAction(action: AccountActionDelete.shared)
                    },
                    onCancel: { confirms = false }
                )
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
        Button(title, action: action)
            .buttonStyle(ArclightButtonStyle(kind: kind, isLoading: store.state.activity == activity))
            .disabled(store.state.isBusy)
    }
}

struct AccountMessage: View {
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
