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
    @State private var tabReselects: [AppTab: Int] = [:]
    @State private var homePath: [Route] = []
    @State private var libraryPath: [Route] = []
    @State private var searchPath: [Route] = []
    @State private var settingsPath: [Route] = []
    @State private var settingsPage = Route.servers
    @State private var player: Route?
    @State private var addServer: AddServerSheet?
    @State private var showsPaywall = false
    @State private var homeRefreshes = 0
    @State private var searchRequests = 0
    @Namespace private var titleZoom
    @Environment(\.windowLayout) private var layout

    private var isWide: Bool { layout.isTablet }
    private var tabs: [TabItem<AppTab>] { profiles.state.isKid ? allTabs.filter { $0.value != .settings } : allTabs }
    private var splitsSettings: Bool { layout.tier >= .medium }
    private var showsTabBar: Bool { (splitsSettings && tab == .settings) || currentPath.wrappedValue.isEmpty }

    private var currentPath: Binding<[Route]> {
        switch tab {
        case .home: $homePath
        case .library: $libraryPath
        case .search: $searchPath
        case .settings: $settingsPath
        }
    }

    var body: some View {
        ZStack {
            stack(.home, path: $homePath) {
                HomeView(
                    isWide: isWide,
                    showsMediaBadges: appearance.state.showsMediaBadges,
                    isCarouselOn: appearance.state.showsCarousel,
                    carouselResumes: appearance.state.carouselResumes,
                    tintsPage: appearance.state.tintsHome,
                    profile: profiles.state.active,
                    onProfiles: openProfiles,
                    onNeedsServer: { if profiles.state.isMainActive { addServer = .onboarding } }
                )
            }
            stack(.library, path: $libraryPath) {
                LibraryView(showsMediaBadges: appearance.state.showsMediaBadges)
            }
            stack(.search, path: $searchPath) {
                SearchView()
            }
            .withoutGlitches()
            if splitsSettings {
                settingsSplit
            } else {
                stack(.settings, path: $settingsPath) {
                    SettingsView(appearance: appearance, pro: pro, profiles: profiles)
                }
            }
        }
        .glitchArrival(on: profiles.state.active?.id)
        .overlay(alignment: .bottom) {
            if showsTabBar {
                FloatingTabBar(tabs: tabs, selection: $tab, showsAllLabels: isWide) { reselect() }.padding(.bottom, Space.xs)
            }
        }
        .ignoresSafeArea(.keyboard, edges: .bottom)
        .background { AppShortcutKeys(isAvailable: isAvailable, onShortcut: perform) }
        .itemMenuHost(itemMenu, bottomInset: showsTabBar ? tabBarClearance : Space.l)
        .environment(\.navigate, NavigateAction { append($0) })
        .environment(\.titleZoom, zoomNamespace)
        .environment(\.homeRefreshes, homeRefreshes)
        .environment(\.searchRequests, searchRequests)
        .environment(\.blursBackdrops, appearance.state.blursBackdrops)
        .overlay { CastSignInOverlay() }
        .sheet(item: $addServer) { sheet in
            AddServerView(isOnboarding: sheet == .onboarding) { addServer = nil }
                .interactiveDismissDisabled(sheet == .onboarding)
        }
        .sheet(isPresented: $showsPaywall) {
            if layout.tier >= .medium, layout.isLandscape {
                paywall
                    .frame(
                        idealWidth: tabletPaywallWidth,
                        maxWidth: .infinity,
                        idealHeight: min(layout.size.height - Space.xxl * 2, tabletPaywallMaxHeight),
                        maxHeight: .infinity
                    )
                    .presentationSizing(.fitted)
            } else {
                paywall
            }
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
    }

    private var paywall: some View {
        PaywallView(pro: pro) { showsPaywall = false }
    }

    private var zoomNamespace: Namespace.ID? {
        appearance.state.zoomsIntoTitles ? titleZoom : nil
    }

    private var isCovered: Bool {
        player != nil || addServer != nil || showsPaywall || profiles.state.showsPicker
    }

    private func isAvailable(_ shortcut: AppShortcut) -> Bool {
        guard !isCovered else { return false }
        return switch shortcut {
        case .back: !currentPath.wrappedValue.isEmpty
        case .refresh: tab == .home && homePath.isEmpty
        case .settings: !profiles.state.isKid
        default: true
        }
    }

    private func perform(_ shortcut: AppShortcut) {
        if let sheet = PresentedSheet.current {
            if shortcut == .back { sheet.close() }
            return
        }
        switch shortcut {
        case .home: open(.home)
        case .library: open(.library)
        case .search: open(.search)
        case .settings: open(.settings)
        case .find:
            open(.search)
            searchRequests += 1
        case .back: currentPath.wrappedValue.removeLast()
        case .refresh: homeRefreshes += 1
        }
    }

    private func open(_ target: AppTab) {
        if tab != target {
            UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
            withAnimation(.snappy) { tab = target }
        } else if currentPath.wrappedValue.isEmpty {
            reselect()
        } else {
            currentPath.wrappedValue = []
        }
    }

    private func reselect() {
        tabReselects[tab, default: 0] += 1
    }

    private func openProfiles() {
        if profiles.state.hasProfiles { return profiles.viewModel.onAction(action: ProfilesActionShowPicker.shared) }
        homePath.append(.profile(.manage))
    }

    private func playCasts() async {
        for await request in ArclightShared.shared.castReceiver().requests {
            play(.player(sourceId: request.sourceId, itemId: request.itemId, start: request.start))
        }
    }

    private func play(_ route: Route) {
        var transaction = Transaction()
        transaction.disablesAnimations = true
        withTransaction(transaction) { player = route }
    }

    private func append(_ route: Route) {
        if route.isPlayer { return play(route) }
        currentPath.wrappedValue.append(route)
    }

    private func resetNavigation() {
        homePath = []
        libraryPath = []
        searchPath = []
        settingsPath = []
        settingsPage = .servers
        player = nil
        tab = .home
    }

    private func stack<Content: View>(_ value: AppTab, path: Binding<[Route]>, @ViewBuilder root: () -> Content) -> some View {
        NavigationStack(path: presentingPlayer(path)) {
            root()
                .safeAreaPadding(.bottom, tabBarClearance)
                .navigationDestination(for: Route.self) { destination($0).titleZoomDestination($0, in: zoomNamespace) }
        }
        .environment(\.tabReselects, tabReselects[value, default: 0])
        .shown(tab == value)
    }

    private var settingsSplit: some View {
        SettingsSplitView(page: $settingsPage, path: presentingPlayer($settingsPath)) {
            SettingsView(appearance: appearance, pro: pro, profiles: profiles)
        } pane: { route in
            destination(route)
        }
        .safeAreaPadding(.bottom, tabBarClearance)
        .environment(\.tabReselects, tabReselects[.settings, default: 0])
        .shown(tab == .settings)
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
        case .titleList(let listId, let title):
            TitleListView(listId: listId, title: title, showsMediaBadges: appearance.state.showsMediaBadges)
        case .person(let sourceId, let personId):
            PersonView(sourceId: sourceId, personId: personId, showsMediaBadges: appearance.state.showsMediaBadges)
        case .favorites:
            FavoritesView(showsMediaBadges: appearance.state.showsMediaBadges)
        case .player(let sourceId, let itemId, let start):
            DarkThemed { PlayerView(sourceId: sourceId, itemId: itemId, start: start) }.id(route)
        case .servers:
            ServersView(onAddServer: { addServer = .adding })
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
        case .whatsNew:
            WhatsNewView()
        case .controls:
            ControlsView()
        case .playbackTest:
            PlaybackTestView()
        case .licenses:
            LicensesView()
        case .license(let name):
            LicenseView(library: OpenSourceLibraries.shared.named(name: name, platform: .apple))
        case .appearance:
            AppearanceView(appearance: appearance)
        case .motionSettings:
            MotionSettingsView(appearance: appearance)
        case .homeLayout:
            HomeLayoutView(appearance: appearance)
        case .addHomeRow:
            AddHomeRowView()
        case .account:
            AccountView(pro: pro)
        case .audioLanguage:
            AudioLanguageView()
        case .subtitleLanguage:
            SubtitleLanguageView()
        case .playerSettings:
            PlayerSettingsView()
        case .profile(let route):
            ProfileRouteView(route: route, profiles: profiles, navigator: ProfileNavigator(path: $settingsPath) { .profile($0) })
        }
    }
}

private extension View {
    func shown(_ isShown: Bool) -> some View {
        opacity(isShown ? 1 : 0).animation(nil, value: isShown).allowsHitTesting(isShown)
    }
}

enum AddServerSheet: Identifiable {
    case onboarding, adding

    var id: Self { self }
}
