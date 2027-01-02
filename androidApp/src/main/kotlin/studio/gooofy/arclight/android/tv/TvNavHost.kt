package studio.gooofy.arclight.android.tv

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import studio.gooofy.arclight.android.BrowseRoute
import studio.gooofy.arclight.android.CastRequests
import studio.gooofy.arclight.android.CollectionRoute
import studio.gooofy.arclight.android.DetailRoute
import studio.gooofy.arclight.android.PersonRoute
import studio.gooofy.arclight.android.PlayerRoute
import studio.gooofy.arclight.android.PlaylistRoute
import studio.gooofy.arclight.android.open
import studio.gooofy.arclight.android.play
import studio.gooofy.arclight.android.player.rememberDeviceCapabilities
import studio.gooofy.arclight.android.rememberReducesMotion
import studio.gooofy.arclight.android.tv.profiles.TvEditProfileScreen
import studio.gooofy.arclight.android.tv.profiles.TvPinScreen
import studio.gooofy.arclight.android.tv.profiles.TvProfilePicker
import studio.gooofy.arclight.android.tv.settings.TvSettingsExits
import studio.gooofy.arclight.android.tv.settings.TvSettingsScreen
import studio.gooofy.arclight.android.tv.setup.PhoneSetupEvent
import studio.gooofy.arclight.android.tv.setup.PhoneSetupInvite
import studio.gooofy.arclight.android.tv.setup.TvSetupScreen
import studio.gooofy.arclight.android.tv.setup.rememberPhoneSetup
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.features.account.presentation.AccountViewModel
import studio.gooofy.arclight.features.library.presentation.CollectionAction
import studio.gooofy.arclight.features.library.presentation.CollectionViewModel
import studio.gooofy.arclight.features.library.presentation.DetailAction
import studio.gooofy.arclight.features.library.presentation.DetailViewModel
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.LibraryTabAction
import studio.gooofy.arclight.features.library.presentation.LibraryTabViewModel
import studio.gooofy.arclight.features.library.presentation.PlaylistAction
import studio.gooofy.arclight.features.library.presentation.PlaylistViewModel
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.pro.presentation.ProViewModel
import studio.gooofy.arclight.features.profiles.presentation.ProfilesAction
import studio.gooofy.arclight.features.profiles.presentation.ProfilesEffect
import studio.gooofy.arclight.features.profiles.presentation.ProfilesViewModel
import studio.gooofy.arclight.features.settings.domain.AppearanceSettings
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.features.sources.presentation.AddServerAction
import studio.gooofy.arclight.features.sources.presentation.AddServerViewModel
import studio.gooofy.arclight.ui.components.DenBackground
import studio.gooofy.arclight.ui.components.LocalAppearance
import studio.gooofy.arclight.ui.components.LocalReducesMotion
import studio.gooofy.arclight.ui.components.ProvideWindowLayout
import studio.gooofy.arclight.ui.theme.ArclightDarkTheme

@Serializable private data object TvHomeRoute
@Serializable private data object TvLibraryRoute
@Serializable private data object TvSearchRoute
@Serializable private data object TvSettingsRoute
@Serializable private data object TvFavoritesRoute
@Serializable private data class TvAddSourceRoute(val linksPlex: Boolean = false)
@Serializable private data object TvSetupRoute
@Serializable private data object TvPaywallRoute
@Serializable private data object TvProfilesRoute
@Serializable private data class TvPinRoute(val profileId: String, val opensEditor: Boolean)
@Serializable private data class TvEditProfileRoute(val profileId: String?)

private val LostFocusGrace = 500.milliseconds

@Composable
fun TvNavHost(appearance: AppearanceViewModel, settings: AppearanceSettings) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val tab = backStackEntry?.destination?.tvTab()
    val hidesClock = backStackEntry?.destination?.hidesClock() == true
    val home: HomeViewModel = koinViewModel()
    val homeState by home.state.collectAsStateWithLifecycle()
    val profiles: ProfilesViewModel = koinViewModel()
    val profilesState by profiles.state.collectAsStateWithLifecycle()
    val menuEntry = rememberEntry()
    val content = rememberEntry()
    var isMenuOpen by remember { mutableStateOf(false) }
    var opensMenu by remember { mutableStateOf(false) }
    var coversMenu by remember { mutableStateOf(false) }
    var pageOwnsBack by remember { mutableStateOf(false) }
    var hasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(homeState.hasServers) {
        if (!homeState.hasServers) navController.navigate(TvSetupRoute) { launchSingleTop = true }
    }
    val invite = rememberPhoneSetup(isActive = backStackEntry?.destination?.takesPhoneSetup() == true) { navController.handle(it) }
    ProfileNavigation(profiles, navController)
    RecoversLostFocus(hasFocus, content)
    ProvideWindowLayout {
        CompositionLocalProvider(LocalAppearance provides settings, LocalReducesMotion provides rememberReducesMotion()) {
            DenBackground(Modifier.onFocusChanged { hasFocus = it.hasFocus }, showsAmbient = true) {
                TvItemMenuHost(koinViewModel(), onPlay = navController::play, onOpen = navController::open) {
                    Box(Modifier.fillMaxSize().focusRequester(content).focusGroup()) {
                        NavHost(
                            navController,
                            startDestination = TvHomeRoute,
                            enterTransition = { fadeIn() },
                            exitTransition = { fadeOut() },
                        ) {
                            composable<TvHomeRoute> {
                                RefreshOnReturn { home.onAction(HomeAction.Refresh) }
                                TvHomeScreen(home, isMenuOpen = { isMenuOpen }, onResume = { if (settings.resumeCardsPlay) navController.play(it) else navController.open(it) }, onOpen = navController::open)
                            }
                            composable<TvLibraryRoute> {
                                val library: LibraryTabViewModel = koinViewModel()
                                RefreshOnReturn { library.onAction(LibraryTabAction.Refresh) }
                                TvLibraryScreen(
                                    library,
                                    homeState.offTheAirNotice.takeIf { homeState.isOffTheAir },
                                    browseViewModel = { segment -> koinViewModel(key = segment.toString()) { parametersOf(segment.target) } },
                                    isMenuOpen = { isMenuOpen },
                                    onOpen = navController::open,
                                    onOpenFavorites = { navController.navigate(TvFavoritesRoute) },
                                )
                            }
                            composable<TvSearchRoute> {
                                TvSearchScreen(
                                    koinViewModel(),
                                    onOpen = navController::open,
                                    onOpenPerson = { navController.navigate(PersonRoute(it.sourceId.value, it.person.id.value)) },
                                    onBrowse = { navController.navigate(BrowseRoute(it.target, it.name)) },
                                )
                            }
                            titlePages(navController)
                            composable<TvSettingsRoute> {
                                TvSettingsScreen(home, appearance, profiles, remember(navController) { navController.settingsExits() }, onOwnsBack = { pageOwnsBack = it })
                            }
                            composable<TvAddSourceRoute> { entry ->
                                val addServer: AddServerViewModel = koinViewModel()
                                LaunchedEffect(addServer) { if (entry.toRoute<TvAddSourceRoute>().linksPlex) addServer.onAction(AddServerAction.ChooseKind(SourceKind.Plex)) }
                                TvAddServerScreen(addServer, invite, onCoversMenu = { coversMenu = it }, onServerAdded = navController::finishAddingServer)
                            }
                            composable<TvSetupRoute> { SetupDestination(homeState.servers.map { it.name }, invite, navController) }
                            composable<TvPaywallRoute> { PaywallDestination(navController) }
                            profilePages(navController, profiles)
                        }
                    }
                }
                CastRequests(navController)
                TvCastSignIn(koinViewModel())
                if (!hidesClock) TvClock(Modifier.align(Alignment.TopEnd).padding(top = TvSpace.top, end = TvSpace.edge))
                if (tab != null && homeState.hasServers && !coversMenu) {
                    MenuBackHandler(navController, tab, isMenuOpen, isEnabled = !pageOwnsBack) {
                        opensMenu = true
                        menuEntry.requestFocus()
                        opensMenu = false
                    }
                    TvRail(
                        TvTab.entries.filter { it != TvTab.Settings || !profilesState.isKid },
                        tab,
                        isMenuOpen,
                        profilesState.active,
                        menuEntry,
                        content,
                        opensOnFocus = { isMenuOpen || opensMenu },
                        onOpenChange = { isMenuOpen = it },
                        onSelect = { if (it == tab) content.requestFocus() else navController.select(it) },
                        onProfile = { navController.navigate(TvProfilesRoute) },
                    )
                }
            }
        }
    }
}

private fun NavGraphBuilder.titlePages(navController: NavController) {
    composable<TvFavoritesRoute> { TvFavoritesScreen(koinViewModel(), navController::open) }
    composable<DetailRoute> { entry ->
        val route = entry.toRoute<DetailRoute>()
        val output by koinInject<PlaybackPreferences>().tvOutput.collectAsStateWithLifecycle()
        val capabilities = rememberDeviceCapabilities(output.sendsOriginalSound)
        val viewModel: DetailViewModel = koinViewModel { parametersOf(SourceId(route.sourceId), ItemId(route.itemId), capabilities) }
        RefreshOnReturn { viewModel.onAction(DetailAction.Refresh) }
        TvTitleScreen(viewModel, navController::play, navController::open) { navController.navigate(PersonRoute(route.sourceId, it.id.value)) }
    }
    composable<CollectionRoute> { entry ->
        val route = entry.toRoute<CollectionRoute>()
        val viewModel: CollectionViewModel = koinViewModel { parametersOf(SourceId(route.sourceId), ItemId(route.itemId)) }
        RefreshOnReturn { viewModel.onAction(CollectionAction.Refresh) }
        TvCollectionScreen(viewModel, navController::play, navController::open)
    }
    composable<PlaylistRoute> { entry ->
        val route = entry.toRoute<PlaylistRoute>()
        val viewModel: PlaylistViewModel = koinViewModel { parametersOf(SourceId(route.sourceId), ItemId(route.itemId)) }
        RefreshOnReturn { viewModel.onAction(PlaylistAction.Refresh) }
        TvPlaylistScreen(viewModel, route.title, navController::play)
    }
    composable<PersonRoute> { entry ->
        val route = entry.toRoute<PersonRoute>()
        TvPersonScreen(koinViewModel { parametersOf(SourceId(route.sourceId), ItemId(route.personId)) }, navController::open)
    }
    composable<PlayerRoute> { entry ->
        val route = entry.toRoute<PlayerRoute>()
        ArclightDarkTheme {
            TvPlayerScreen(SourceId(route.sourceId), ItemId(route.itemId), route.start) { navController.popBackStack(route, inclusive = true) }
        }
    }
    composable<BrowseRoute> { entry ->
        val route = entry.toRoute<BrowseRoute>()
        TvBrowseScreen(koinViewModel { parametersOf(route.target) }, route.title, navController::open)
    }
}

@Composable
private fun RecoversLostFocus(hasFocus: Boolean, content: FocusRequester) {
    LaunchedEffect(hasFocus) {
        while (!hasFocus) {
            delay(LostFocusGrace)
            content.requestFocus()
        }
    }
}

@Composable
private fun MenuBackHandler(navController: NavController, tab: TvTab, isMenuOpen: Boolean, isEnabled: Boolean, onOpenMenu: () -> Unit) {
    val destination = navController.currentBackStackEntry?.destination
    BackHandler(enabled = isEnabled && !isMenuOpen && destination?.hasRoute<TvAddSourceRoute>() == false, onBack = onOpenMenu)
    BackHandler(enabled = isMenuOpen && tab != TvTab.Home) { navController.select(TvTab.Home) }
}

@Composable
private fun RefreshOnReturn(onRefresh: () -> Unit) {
    var hasResumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (hasResumed) onRefresh()
        hasResumed = true
        onPauseOrDispose {}
    }
}

@Composable
private fun SetupDestination(servers: List<String>, invite: PhoneSetupInvite?, navController: NavController) {
    val activity = LocalActivity.current
    val pro by koinViewModel<ProViewModel>().state.collectAsStateWithLifecycle()
    BackHandler { activity?.finish() }
    TvSetupScreen(
        invite,
        servers,
        koinViewModel(),
        koinViewModel(),
        isPro = pro.isPro,
        onAddServer = { navController.navigate(TvAddSourceRoute()) },
        onOpenPaywall = { navController.navigate(TvPaywallRoute) },
        onFinished = { navController.popBackStack<TvSetupRoute>(inclusive = true) },
    )
}

@Composable
private fun PaywallDestination(navController: NavController) {
    val pro by koinViewModel<ProViewModel>().state.collectAsStateWithLifecycle()
    val accountViewModel: AccountViewModel = koinViewModel()
    val account by accountViewModel.state.collectAsStateWithLifecycle()
    TvPaywallScreen(koinViewModel(), pro.status.isActive, account, accountViewModel::onAction) { navController.popBackStack<TvPaywallRoute>(inclusive = true) }
}

private fun NavGraphBuilder.profilePages(navController: NavController, profiles: ProfilesViewModel) {
    composable<TvProfilesRoute> {
        val state by profiles.state.collectAsStateWithLifecycle()
        val activity = LocalActivity.current
        BackHandler(enabled = state.showsPicker) { activity?.finish() }
        TvProfilePicker(
            state,
            onChoose = {
                if (it.id == state.active?.id) navController.popBackStack<TvProfilesRoute>(inclusive = true)
                profiles.onAction(ProfilesAction.Choose(it.id))
            },
            onAdd = { navController.navigate(TvEditProfileRoute(null)) },
        )
    }
    composable<TvPinRoute> { entry ->
        val route = entry.toRoute<TvPinRoute>()
        TvPinScreen(koinViewModel { parametersOf(route.profileId) }) {
            navController.popBackStack()
            if (route.opensEditor) navController.navigate(TvEditProfileRoute(route.profileId)) else profiles.onAction(ProfilesAction.Unlocked(route.profileId))
        }
    }
    composable<TvEditProfileRoute> { entry ->
        TvEditProfileScreen(koinViewModel { parametersOf(entry.toRoute<TvEditProfileRoute>().profileId) }) { navController.popBackStack() }
    }
}

@Composable
private fun ProfileNavigation(profiles: ProfilesViewModel, navController: NavController) {
    val state by profiles.state.collectAsStateWithLifecycle()
    val activeId = state.active?.id
    var shownActiveId by rememberSaveable { mutableStateOf(activeId) }
    LaunchedEffect(profiles) {
        profiles.effects.collect { if (it is ProfilesEffect.AskPin) navController.navigate(TvPinRoute(it.id, opensEditor = false)) }
    }
    LaunchedEffect(state.showsPicker) {
        if (state.showsPicker) navController.navigate(TvProfilesRoute) { launchSingleTop = true } else navController.popBackStack<TvProfilesRoute>(inclusive = true)
    }
    LaunchedEffect(activeId) {
        if (activeId == null || activeId == shownActiveId) return@LaunchedEffect
        shownActiveId = activeId
        navController.navigate(TvHomeRoute) { popUpTo(navController.graph.id) { inclusive = true } }
    }
}

private fun NavController.settingsExits() = TvSettingsExits(
    addSource = { navigate(TvAddSourceRoute()) },
    editProfile = { profile, isLocked -> navigate(if (profile != null && isLocked) TvPinRoute(profile.id, opensEditor = true) else TvEditProfileRoute(profile?.id)) },
    switchProfile = { navigate(TvProfilesRoute) },
    openPaywall = { navigate(TvPaywallRoute) },
)

private fun NavController.handle(event: PhoneSetupEvent) {
    val isAdding = currentDestination?.hasRoute<TvAddSourceRoute>() == true
    when (event) {
        PhoneSetupEvent.ServerAdded -> if (isAdding) finishAddingServer()
        PhoneSetupEvent.LinkPlex -> navigate(TvAddSourceRoute(linksPlex = true)) { if (isAdding) popUpTo<TvAddSourceRoute> { inclusive = true } }
    }
}

private fun NavController.finishAddingServer() {
    if (!popBackStack<TvSetupRoute>(inclusive = true)) popBackStack<TvAddSourceRoute>(inclusive = true)
}

private fun NavDestination.takesPhoneSetup() = hasRoute<TvSetupRoute>() || hasRoute<TvAddSourceRoute>()

private fun NavDestination.hidesClock() = hasRoute<PlayerRoute>() || hasRoute<TvSetupRoute>() || hasRoute<TvProfilesRoute>()

private fun NavDestination.tvTab(): TvTab? = when {
    hasRoute<TvHomeRoute>() -> TvTab.Home
    hasRoute<TvLibraryRoute>() -> TvTab.Library
    hasRoute<TvSearchRoute>() -> TvTab.Search
    hasRoute<TvSettingsRoute>() || hasRoute<TvAddSourceRoute>() -> TvTab.Settings
    else -> null
}

private val TvTab.route: Any
    get() = when (this) {
        TvTab.Home -> TvHomeRoute
        TvTab.Library -> TvLibraryRoute
        TvTab.Search -> TvSearchRoute
        TvTab.Settings -> TvSettingsRoute
    }

private fun NavController.select(tab: TvTab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
