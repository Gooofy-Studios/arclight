import Shared
import SwiftUI

typealias AppearanceStore = ViewModelStore<AppearanceViewModel, AppearanceSettings>

enum AppTab: Hashable { case home, library, search, settings }

private let allTabs = [
    TabItem(value: AppTab.home, label: "Home", icon: .home),
    TabItem(value: AppTab.library, label: "Library", icon: .lib),
    TabItem(value: AppTab.search, label: "Search", icon: .search),
    TabItem(value: AppTab.settings, label: "Settings", icon: .gear),
]
private let tabBarClearance: CGFloat = 84

struct RootView: View {
    let appearance: AppearanceStore
    let pro: ProStore
    let profiles: ProfilesStore
    let itemMenu: ItemMenuStore
    @State private var tab = AppTab.home
    @State private var homePath: [Route] = []
    @State private var libraryPath: [Route] = []
    @State private var searchPath: [Route] = []
    @State private var settingsPath: [Route] = []
    @State private var player: Route?
    @State private var addServer: AddServerSheet?
    @State private var showsPaywall = false
    @Environment(\.horizontalSizeClass) private var sizeClass

    private var isWide: Bool { sizeClass == .regular }
    private var tabs: [TabItem<AppTab>] { profiles.state.isKid ? allTabs.filter { $0.value != .settings } : allTabs }
    private var isPlaying: Bool { player != nil }
    private var isIntroOfferDue: Bool { pro.state.hasIntroOffer && !isPlaying }
    private var showsTabBar: Bool {
        switch tab {
        case .home: homePath.isEmpty
        case .library: libraryPath.isEmpty
        case .search: searchPath.isEmpty
        case .settings: settingsPath.isEmpty
        }
    }

    var body: some View {
        ZStack {
            stack(.home, path: $homePath) {
                HomeView(
                    isWide: isWide,
                    showsMediaBadges: appearance.state.showsMediaBadges,
                    profile: profiles.state.hasProfiles ? profiles.state.active : nil,
                    isPro: pro.state.isPro,
                    onProfiles: { profiles.viewModel.onAction(action: ProfilesActionShowPicker.shared) },
                    onNeedsServer: { if profiles.state.isMainActive { addServer = .onboarding } }
                )
            }
            stack(.library, path: $libraryPath) {
                LibraryView(showsMediaBadges: appearance.state.showsMediaBadges)
            }
            stack(.search, path: $searchPath) {
                SearchView()
            }
            stack(.settings, path: $settingsPath) {
                SettingsView(appearance: appearance, pro: pro, profiles: profiles)
            }
        }
        .overlay(alignment: isWide ? .top : .bottom) {
            if showsTabBar { tabBar }
        }
        .itemMenuHost(itemMenu, bottomInset: showsTabBar && !isWide ? tabBarClearance : Space.l)
        .environment(\.navigate, NavigateAction { append($0) })
        .overlay { CastSignInOverlay() }
        .sheet(item: $addServer) { sheet in
            AddServerView(isOnboarding: sheet == .onboarding) { addServer = nil }
                .interactiveDismissDisabled(sheet == .onboarding)
        }
        .sheet(isPresented: $showsPaywall) {
            PaywallView(pro: pro) { showsPaywall = false }
        }
        .fullScreenCover(item: $player) { route in
            destination(route)
        }
        .fullScreenCover(isPresented: Binding(get: { profiles.state.showsPicker }, set: { _ in })) {
            ProfilePickerView(profiles: profiles)
        }
        .onChange(of: profiles.state.active?.id) { resetNavigation() }
        .task { await playCasts() }
        .environment(\.openPaywall, OpenPaywallAction { showsPaywall = true })
        .onChange(of: isIntroOfferDue, initial: true) { _, isDue in
            guard isDue else { return }
            pro.viewModel.onAction(action: ProActionIntroOfferShown.shared)
            showsPaywall = true
        }
    }

    private func playCasts() async {
        for await request in ArclightShared.shared.castReceiver().requests {
            play(.player(sourceId: request.sourceId, itemId: request.itemId, start: request.start))
        }
    }

    private func play(_ route: Route) {
        player = route
    }

    private func append(_ route: Route) {
        if route.isPlayer { return play(route) }
        switch tab {
        case .home: homePath.append(route)
        case .library: libraryPath.append(route)
        case .search: searchPath.append(route)
        case .settings: settingsPath.append(route)
        }
    }

    private func resetNavigation() {
        homePath = []
        libraryPath = []
        searchPath = []
        settingsPath = []
        player = nil
        tab = .home
    }

    private func stack<Content: View>(_ value: AppTab, path: Binding<[Route]>, @ViewBuilder root: () -> Content) -> some View {
        NavigationStack(path: presentingPlayer(path)) {
            root()
                .safeAreaPadding(isWide ? .top : .bottom, tabBarClearance)
                .navigationDestination(for: Route.self) { destination($0) }
        }
        .opacity(tab == value ? 1 : 0)
        .allowsHitTesting(tab == value)
    }

    private func presentingPlayer(_ path: Binding<[Route]>) -> Binding<[Route]> {
        Binding(
            get: { path.wrappedValue },
            set: { routes in
                path.wrappedValue = routes.filter { !$0.isPlayer }
                if let route = routes.last(where: \.isPlayer) { play(route) }
            }
        )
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
            DetailView(sourceId: sourceId, itemId: itemId, showsMediaBadges: appearance.state.showsMediaBadges)
        case .playlist(let sourceId, let itemId, let title):
            PlaylistView(sourceId: sourceId, itemId: itemId, title: title)
        case .collection(let sourceId, let itemId):
            CollectionView(sourceId: sourceId, itemId: itemId, showsMediaBadges: appearance.state.showsMediaBadges)
        case .person(let sourceId, let personId):
            PersonView(sourceId: sourceId, personId: personId, showsMediaBadges: appearance.state.showsMediaBadges)
        case .favorites:
            FavoritesView(showsMediaBadges: appearance.state.showsMediaBadges)
        case .player(let sourceId, let itemId, let start):
            DarkThemed { PlayerView(sourceId: sourceId, itemId: itemId, start: start) }.id(route)
        case .servers:
            ServersView(pro: pro, onAddServer: { addServer = .adding })
        case .server(let sourceId):
            ServerView(sourceId: sourceId)
        case .playbackSettings:
            PlaybackSettingsView()
        case .subtitleSettings:
            SubtitleSettingsView()
        case .trakt:
            TraktView()
        case .about:
            AboutView()
        case .appearance:
            AppearanceView(appearance: appearance)
        case .homeLayout:
            HomeLayoutView()
        case .addHomeRow:
            AddHomeRowView()
        case .account:
            AccountView(pro: pro)
        case .audioLanguage:
            AudioLanguageView()
        case .profile(let route):
            ProfileRouteView(route: route, profiles: profiles, navigator: ProfileNavigator(path: $settingsPath) { .profile($0) })
        }
    }
}

enum AddServerSheet: Identifiable {
    case onboarding, adding

    var id: Self { self }
}
