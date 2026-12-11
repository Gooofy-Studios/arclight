import Shared
import SwiftUI

struct HomeView: View {
    @State private var path: [Route] = []
    @State private var isAddingServer = false

    var body: some View {
        NavigationStack(path: $path) {
            WithViewModel(make: { ViewModelStore(ArclightShared.shared.homeViewModel(), state: \.state) }) { store in
                ServerList(store: store, isAddingServer: $isAddingServer)
            }
            .navigationTitle("Arclight")
            .navigationDestination(for: Route.self, destination: destination)
        }
        .sheet(isPresented: $isAddingServer) {
            NavigationStack { AddServerView { isAddingServer = false } }
        }
    }

    @ViewBuilder
    private func destination(_ route: Route) -> some View {
        switch route {
        case .browse(let sourceId, let parentId, let title):
            BrowseView(sourceId: sourceId, parentId: parentId).navigationTitle(title)
        case .player(let sourceId, let itemId):
            PlayerView(sourceId: sourceId, itemId: itemId)
        }
    }
}

private struct ServerList: View {
    let store: ViewModelStore<HomeViewModel, HomeState>
    @Binding var isAddingServer: Bool

    var body: some View {
        List {
            ForEach(store.state.servers, id: \.sourceIdString) { server in
                Section {
                    if let error = server.error {
                        Text(error.message).foregroundStyle(.red)
                    }
                    ForEach(server.libraries, id: \.libraryId) { library in
                        NavigationLink(library.name, value: Route.browse(sourceId: library.sourceIdString, parentId: library.libraryId, title: library.name))
                    }
                } header: {
                    ServerHeader(name: server.name) {
                        store.viewModel.onAction(action: HomeActionRemoveServer(sourceId: server.sourceId))
                    }
                }
            }
            Button("Add server") { isAddingServer = true }
        }
        .refreshable { store.viewModel.onAction(action: HomeActionRefresh.shared) }
        .onAppear { if !store.state.hasServers { isAddingServer = true } }
        .onChange(of: store.state.hasServers) { _, hasServers in isAddingServer = !hasServers }
    }
}

private struct ServerHeader: View {
    let name: String
    let onRemove: () -> Void

    var body: some View {
        HStack {
            Text(name)
            Spacer()
            Button(role: .destructive, action: onRemove) { Image(systemName: "trash") }
        }
    }
}
