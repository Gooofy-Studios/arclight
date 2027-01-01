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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import org.koin.compose.viewmodel.koinViewModel
import studio.gooofy.arclight.android.rememberReducesMotion
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.headline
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
@Serializable private data object TvAddSourceRoute
@Serializable private data class TvUnbuiltRoute(val title: String)

@Composable
fun TvNavHost(settings: AppearanceSettings) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val tab = backStackEntry?.destination?.tvTab()
    val home: HomeViewModel = koinViewModel()
    val homeState by home.state.collectAsStateWithLifecycle()
    val profiles: ProfilesViewModel = koinViewModel()
    val profilesState by profiles.state.collectAsStateWithLifecycle()
    val menuEntry = rememberEntry()
    val content = rememberEntry()
    var isMenuOpen by remember { mutableStateOf(false) }
    var opensMenu by remember { mutableStateOf(false) }
    var coversMenu by remember { mutableStateOf(false) }

    LaunchedEffect(homeState.hasServers) {
        if (!homeState.hasServers) navController.navigate(TvAddSourceRoute) { launchSingleTop = true }
    }
    ProvideWindowLayout {
        CompositionLocalProvider(LocalAppearance provides settings, LocalReducesMotion provides rememberReducesMotion()) {
            DenBackground(showsAmbient = true) {
                Box(Modifier.fillMaxSize().focusRequester(content).focusGroup()) {
                    NavHost(
                        navController,
                        startDestination = TvHomeRoute,
                        enterTransition = { fadeIn() },
                        exitTransition = { fadeOut() },
                    ) {
                        composable<TvHomeRoute> {
                            RefreshOnReturn(home)
                            TvHomeScreen(home, isMenuOpen = { isMenuOpen }, onOpen = { navController.navigate(TvUnbuiltRoute(it.headline)) })
                        }
                        composable<TvLibraryRoute> { TvUnbuiltPage(TvTab.Library.label) }
                        composable<TvSearchRoute> { TvUnbuiltPage(TvTab.Search.label) }
                        composable<TvSettingsRoute> { TvUnbuiltPage(TvTab.Settings.label, "Add a source") { navController.navigate(TvAddSourceRoute) } }
                        composable<TvUnbuiltRoute> { TvUnbuiltPage(it.toRoute<TvUnbuiltRoute>().title, "Back") { navController.popBackStack() } }
                        composable<TvAddSourceRoute> {
                            val activity = LocalActivity.current
                            BackHandler(enabled = !homeState.hasServers) { activity?.finish() }
                            TvAddServerScreen(koinViewModel(), onCoversMenu = { coversMenu = it }, onServerAdded = { navController.popBackStack(TvHomeRoute, inclusive = false) })
                        }
                    }
                }
                TvClock(Modifier.align(Alignment.TopEnd).padding(top = TvSpace.top, end = TvSpace.edge))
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

@Composable
private fun MenuBackHandler(navController: NavController, tab: TvTab, isMenuOpen: Boolean, onOpenMenu: () -> Unit) {
    val destination = navController.currentBackStackEntry?.destination
    BackHandler(enabled = !isMenuOpen && destination?.hasRoute<TvAddSourceRoute>() == false, onBack = onOpenMenu)
    BackHandler(enabled = isMenuOpen && tab != TvTab.Home) { navController.select(TvTab.Home) }
}

@Composable
private fun RefreshOnReturn(home: HomeViewModel) {
    var hasResumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (hasResumed) home.onAction(HomeAction.Refresh)
        hasResumed = true
        onPauseOrDispose {}
    }
}

@Composable
private fun TvUnbuiltPage(title: String, action: String = "Not built yet", onAction: () -> Unit = {}) {
    val entry = rememberEntry()
    TvPage(entry) {
        Column(Modifier.padding(start = TvSpace.content, top = TvSpace.top)) {
            TvHeading(title, "This page comes in a later step.")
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
