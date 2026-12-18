import Shared
import SwiftUI

private typealias HomeStore = ViewModelStore<HomeViewModel, HomeState>

private func makeHomeStore() -> HomeStore {
    ViewModelStore(ArclightShared.shared.homeViewModel(), state: \.state)
}

struct ServersView: View {
    let pro: ProStore
    let onAddServer: () -> Void
    @Environment(\.openPaywall) private var openPaywall

    var body: some View {
        WithViewModel(make: makeHomeStore) { home in
            WithViewModel(make: { ViewModelStore(ArclightShared.shared.accountViewModel(), state: \.state) }) { account in
                SettingsPage(title: ServersCopy.shared.TITLE, action: TitleAction(label: ServersCopy.shared.ADD) { add(serverCount: home.state.servers.count) }) {
                    if !home.state.servers.isEmpty {
                        SettingsGroup(footer: account.state.syncsServers ? ServersCopy.shared.SYNCED_NOTE : nil) {
                            ForEach(Array(home.state.servers.enumerated()), id: \.element.sourceIdValue) { index, server in
                                if index > 0 { ListDivider() }
                                ServerRow(server: server)
                            }
                        }
                    }
                }
            }
        }
    }

    private func add(serverCount: Int) {
        if pro.state.canAddServer(serverCount: Int32(serverCount)) { onAddServer() } else { openPaywall() }
    }
}

private struct ServerRow: View {
    let server: ServerSection

    var body: some View {
        NavigationLink(value: Route.server(sourceId: server.sourceIdValue)) {
            ListRow(title: server.name, subtitle: server.summary, showsChevron: true) {
                ServerLogo()
            } trailing: {
                StatusDot(isHealthy: server.error == nil)
            }
        }
        .buttonStyle(.plain)
    }
}

struct ServerView: View {
    let sourceId: String
    @State private var confirmsRemove = false
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        WithViewModel(make: makeHomeStore) { home in
            if let server = home.state.servers.first(where: { $0.sourceIdValue == sourceId }) {
                SettingsPage(title: server.name, isInline: true) {
                    SettingsGroup {
                        ListRow(title: ServersCopy.shared.NAME, value: server.name, showsChevron: false, leading: { EmptyView() }, trailing: { EmptyView() })
                    }
                    if !server.libraries.isEmpty {
                        SettingsGroup(header: ServersCopy.shared.LIBRARIES) {
                            ForEach(Array(server.libraries.enumerated()), id: \.offset) { index, library in
                                if index > 0 { ListDivider() }
                                ListRow(title: library.name, showsChevron: false, leading: { EmptyView() }, trailing: { EmptyView() })
                            }
                        }
                    }
                    SettingsGroup {
                        DangerRow(title: ServersCopy.shared.REMOVE) { confirmsRemove = true }
                    }
                }
                .denDialog(isPresented: $confirmsRemove) {
                    DenDialog(
                        icon: .trash,
                        title: ServersCopy.shared.removeTitle(name: server.name),
                        message: ServersCopy.shared.REMOVE_MESSAGE,
                        confirm: ServersCopy.shared.REMOVE_CONFIRM,
                        onConfirm: {
                            confirmsRemove = false
                            home.viewModel.onAction(action: HomeActionRemoveServer(sourceId: server.sourceId))
                            dismiss()
                        },
                        onCancel: { confirmsRemove = false }
                    )
                }
            }
        }
    }
}

private extension ServerSection {
    var summary: String {
        if let error { return error.userMessage }
        return ServersCopy.shared.summary(libraryCount: Int32(libraries.count))
    }
}

struct ServerLogo: View {
    private static let emby = Color(red: 0.32, green: 0.71, blue: 0.29)

    var body: some View {
        Text("E")
            .font(.token(.bodyStrong))
            .foregroundStyle(.white)
            .frame(width: 38, height: 38)
            .background(Self.emby, in: .rect(cornerRadius: Radius.s))
    }
}

struct StatusDot: View {
    private static let healthy = Color(red: 0.56, green: 0.82, blue: 0.6)
    private static let warning = Color(red: 0.91, green: 0.7, blue: 0.36)

    let isHealthy: Bool

    var body: some View {
        Circle().fill(isHealthy ? Self.healthy : Self.warning).frame(width: 8, height: 8)
    }
}
