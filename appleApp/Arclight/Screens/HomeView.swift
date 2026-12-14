import Shared
import SwiftUI

struct HomeView: View {
    let isWide: Bool
    let onNeedsServer: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.homeViewModel(), state: \.state) }) { store in
            HomeContent(store: store, isWide: isWide, onNeedsServer: onNeedsServer)
        }
        .denScreen()
    }
}

private struct HomeContent: View {
    let store: ViewModelStore<HomeViewModel, HomeState>
    let isWide: Bool
    let onNeedsServer: () -> Void
    @Environment(\.theme) private var theme

    private var inset: CGFloat { isWide ? 40 : Space.xl }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xxl) {
                VStack(alignment: .leading, spacing: Space.l) {
                    if !isWide { Wordmark() }
                    greeting
                }
                .padding(.horizontal, inset)
                ForEach(store.state.servers, id: \.sourceIdValue) { server in
                    ServerShelf(server: server, inset: inset)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, Space.xs)
        }
        .refreshable { store.viewModel.onAction(action: HomeActionRefresh.shared) }
        .onAppear { if !store.state.hasServers { onNeedsServer() } }
        .onChange(of: store.state.hasServers) { _, hasServers in if !hasServers { onNeedsServer() } }
    }

    private var greeting: some View {
        VStack(alignment: .leading, spacing: 7) {
            Text(HomeGreeting.shared.forHour(hour: Int32(Calendar.current.component(.hour, from: .now))))
                .textStyle(.largeTitle)
            if let summary {
                Text(summary).textStyle(.body).foregroundStyle(theme.colors.muted)
            }
        }
    }

    private var summary: String? {
        switch store.state.servers.count {
        case 0: nil
        case 1: "Your libraries are ready."
        default: "Your libraries from \(store.state.servers.count) servers."
        }
    }
}

private struct ServerShelf: View {
    let server: ServerSection
    let inset: CGFloat
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            SectionHeader(text: server.name).padding(.horizontal, inset)
            if let error = server.error {
                Text(error.userMessage).textStyle(.secondary).foregroundStyle(theme.colors.accent).padding(.horizontal, inset)
            }
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(spacing: Space.s) {
                    ForEach(server.libraries, id: \.idValue) { library in
                        NavigationLink(value: Route.browse(sourceId: library.sourceIdValue, parentId: library.idValue, title: library.name)) {
                            LibraryCard(library: library)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, inset - Space.xxs)
                .padding(.top, Space.s)
                .padding(.bottom, Space.xl)
            }
        }
    }
}

private struct LibraryCard: View {
    let library: Library

    var body: some View {
        Artwork(imageUrl: library.imageUrl, aspectRatio: 16 / 9, radius: Radius.l)
            .frame(width: 260)
            .overlay(alignment: .bottomLeading) {
                ZStack(alignment: .bottomLeading) {
                    LinearGradient(colors: [.clear, .black.opacity(0.8)], startPoint: .center, endPoint: .bottom)
                    Text(library.name).textStyle(.bodyStrong).foregroundStyle(.white).padding(Space.s)
                }
                .clipShape(.rect(cornerRadius: Radius.l))
            }
    }
}
