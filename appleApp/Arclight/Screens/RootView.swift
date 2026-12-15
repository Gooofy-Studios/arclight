import Shared
import SwiftUI

typealias AppearanceStore = ViewModelStore<AppearanceViewModel, AppearanceSettings>

enum AppTab: Hashable { case home, search, settings }

private let tabs = [
    TabItem(value: AppTab.home, label: "Home", icon: .home),
    TabItem(value: AppTab.search, label: "Search", icon: .search),
    TabItem(value: AppTab.settings, label: "Settings", icon: .gear),
]
private let tabBarClearance: CGFloat = 84

struct RootView: View {
    let appearance: AppearanceStore
    @State private var tab = AppTab.home
    @State private var homePath: [Route] = []
    @State private var searchPath: [Route] = []
    @State private var settingsPath: [Route] = []
    @State private var addServer: AddServerSheet?
    @Environment(\.horizontalSizeClass) private var sizeClass

    private var isWide: Bool { sizeClass == .regular }
    private var showsTabBar: Bool {
        switch tab {
        case .home: homePath.isEmpty
        case .search: searchPath.isEmpty
        case .settings: settingsPath.isEmpty
        }
    }

    var body: some View {
        ZStack {
            stack(.home, path: $homePath) {
                HomeView(isWide: isWide, showsMediaBadges: appearance.state.showsMediaBadges, onNeedsServer: { addServer = .onboarding })
            }
            stack(.search, path: $searchPath) {
                SearchView()
            }
            stack(.settings, path: $settingsPath) {
                SettingsView(appearance: appearance, onAddServer: { addServer = .adding })
            }
        }
        .overlay(alignment: isWide ? .top : .bottom) {
            if showsTabBar { tabBar }
        }
        .sheet(item: $addServer) { sheet in
            AddServerView(isOnboarding: sheet == .onboarding) { addServer = nil }
                .interactiveDismissDisabled(sheet == .onboarding)
        }
    }

    private func stack<Content: View>(_ value: AppTab, path: Binding<[Route]>, @ViewBuilder root: () -> Content) -> some View {
        NavigationStack(path: path) {
            root()
                .safeAreaPadding(isWide ? .top : .bottom, tabBarClearance)
                .navigationDestination(for: Route.self) { destination($0) }
        }
        .opacity(tab == value ? 1 : 0)
        .allowsHitTesting(tab == value)
    }

    @ViewBuilder private var tabBar: some View {
        if isWide {
            ZStack {
                Wordmark().frame(maxWidth: .infinity, alignment: .leading)
                FloatingTabBar(tabs: tabs, selection: $tab, showsAllLabels: true)
            }
            .padding(.horizontal, 40)
            .padding(.top, Space.s)
        } else {
            FloatingTabBar(tabs: tabs, selection: $tab).padding(.bottom, Space.xs)
        }
    }

    @ViewBuilder private func destination(_ route: Route) -> some View {
        switch route {
        case .browse(let target, let title):
            BrowseView(target: target, title: title, showsMediaBadges: appearance.state.showsMediaBadges)
        case .detail(let sourceId, let itemId):
            DetailView(sourceId: sourceId, itemId: itemId)
        case .playlist(let sourceId, let itemId, let title):
            PlaylistView(sourceId: sourceId, itemId: itemId, title: title)
        case .player(let sourceId, let itemId, let start):
            DarkThemed { PlayerView(sourceId: sourceId, itemId: itemId, start: start) }
        case .appearance:
            AppearanceView(appearance: appearance)
        case .audioLanguage:
            AudioLanguageView()
        }
    }
}

enum AddServerSheet: Identifiable {
    case onboarding, adding

    var id: Self { self }
}
