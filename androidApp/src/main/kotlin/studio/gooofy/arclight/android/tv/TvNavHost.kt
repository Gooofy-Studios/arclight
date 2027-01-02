package studio.gooofy.arclight.android.tv

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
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
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceId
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
import studio.gooofy.arclight.features.profiles.presentation.ProfilesViewModel
import studio.gooofy.arclight.features.settings.domain.AppearanceSettings
import studio.gooofy.arclight.ui.components.DenBackground
import studio.gooofy.arclight.ui.components.LocalAppearance
import studio.gooofy.arclight.ui.components.LocalReducesMotion
import studio.gooofy.arclight.ui.components.ProvideWindowLayout

@Serializable private data object TvHomeRoute
@Serializable private data object TvLibraryRoute
@Serializable private data object TvSearchRoute
@Serializable private data object TvSettingsRoute
@Serializable private data object TvFavoritesRoute
@Serializable private data object TvAddSourceRoute
@Serializable private data class TvUnbuiltRoute(val title: String)

private const val UNBUILT = "This page comes in a later step."
private val LostFocusGrace = 500.milliseconds

@Composable
fun TvNavHost(settings: AppearanceSettings) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val tab = backStackEntry?.destination?.tvTab()
    val isPlaying = backStackEntry?.destination?.hasRoute<PlayerRoute>() == true
    val home: HomeViewModel = koinViewModel()
    val homeState by home.state.collectAsStateWithLifecycle()
    val profiles: ProfilesViewModel = koinViewModel()
    val profilesState by profiles.state.collectAsStateWithLifecycle()
    val menuEntry = rememberEntry()
    val content = rememberEntry()
    var isMenuOpen by remember { mutableStateOf(false) }
    var opensMenu by remember { mutableStateOf(false) }
    var coversMenu by remember { mutableStateOf(false) }
    var hasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(homeState.hasServers) {
        if (!homeState.hasServers) navController.navigate(TvAddSourceRoute) { launchSingleTop = true }
    }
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
                                TvHomeScreen(home, isMenuOpen = { isMenuOpen }, onOpen = navController::open)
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
                            composable<TvSettingsRoute> { TvUnbuiltPage(TvTab.Settings.label, "Add a source") { navController.navigate(TvAddSourceRoute) } }
                            composable<TvUnbuiltRoute> {
                                TvUnbuiltPage(it.toRoute<TvUnbuiltRoute>().title, "Back") { navController.popBackStack() }
                            }
                            composable<TvAddSourceRoute> {
                                val activity = LocalActivity.current
                                BackHandler(enabled = !homeState.hasServers) { activity?.finish() }
                                TvAddServerScreen(koinViewModel(), onCoversMenu = { coversMenu = it }, onServerAdded = { navController.popBackStack(TvHomeRoute, inclusive = false) })
                            }
                        }
                    }
                }
                CastRequests(navController)
                TvCastSignIn(koinViewModel())
                if (!isPlaying) TvClock(Modifier.align(Alignment.TopEnd).padding(top = TvSpace.top, end = TvSpace.edge))
                if (tab != null && homeState.hasServers && !coversMenu) {
                    MenuBackHandler(navController, tab, isMenuOpen) {
                        opensMenu = true
                        menuEntry.requestFocus()
                        opensMenu = false
                    }
                    TvRail(
                        tab,
                        isMenuOpen,
                        profilesState.active,
                        menuEntry,
                        content,
                        opensOnFocus = { isMenuOpen || opensMenu },
                        onOpenChange = { isMenuOpen = it },
                        onSelect = { if (it == tab) content.requestFocus() else navController.select(it) },
                        onProfile = { navController.navigate(TvUnbuiltRoute("Profiles")) },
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
        TvPlayerScreen(SourceId(route.sourceId), ItemId(route.itemId), route.start) { navController.popBackStack(route, inclusive = true) }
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
private fun MenuBackHandler(navController: NavController, tab: TvTab, isMenuOpen: Boolean, onOpenMenu: () -> Unit) {
    val destination = navController.currentBackStackEntry?.destination
    BackHandler(enabled = !isMenuOpen && destination?.hasRoute<TvAddSourceRoute>() == false, onBack = onOpenMenu)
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
private fun TvUnbuiltPage(title: String, action: String, onAction: () -> Unit) {
    val entry = rememberEntry()
    TvPage(entry) {
        Column(Modifier.padding(start = TvSpace.content, top = TvSpace.top)) {
            TvHeading(title, UNBUILT)
            TvButton(action, onAction, Modifier.padding(top = 24.dp).entersAt(entry))
        }
    }
}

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
