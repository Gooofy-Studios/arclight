package studio.gooofy.arclight.android

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import studio.gooofy.arclight.android.player.PlayerScreen
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.ui.AddServerScreen
import studio.gooofy.arclight.ui.BrowseScreen
import studio.gooofy.arclight.ui.HomeScreen

@Serializable private data object HomeRoute
@Serializable private data object AddServerRoute
@Serializable private data class BrowseRoute(val sourceId: String, val parentId: String)
@Serializable private data class PlayerRoute(val sourceId: String, val itemId: String)

@Composable
fun ArclightNavHost() {
    val navController = rememberNavController()
    Surface {
        NavHost(navController, startDestination = HomeRoute) {
            composable<HomeRoute> { SafeArea { HomeDestination(navController) } }
            composable<AddServerRoute> {
                SafeArea { AddServerScreen(koinViewModel(), onServerAdded = { navController.popBackStack() }) }
            }
            composable<BrowseRoute> { entry ->
                val route = entry.toRoute<BrowseRoute>()
                SafeArea {
                    BrowseScreen(
                        koinViewModel(key = route.parentId) { parametersOf(SourceId(route.sourceId), ItemId(route.parentId)) },
                        onOpenItem = { navController.open(it) },
                    )
                }
            }
            composable<PlayerRoute> { entry ->
                val route = entry.toRoute<PlayerRoute>()
                PlayerScreen(SourceId(route.sourceId), ItemId(route.itemId), onBack = { navController.popBackStack() })
            }
        }
    }
}

@Composable
private fun SafeArea(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding()) { content() }
}

@Composable
private fun HomeDestination(navController: NavController) {
    val viewModel: HomeViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.hasServers) {
        if (!state.hasServers) navController.navigate(AddServerRoute)
    }
    HomeScreen(
        viewModel,
        onOpenLibrary = { navController.navigate(BrowseRoute(it.sourceId.value, it.id.value)) },
        onAddServer = { navController.navigate(AddServerRoute) },
    )
}

private fun NavController.open(item: MediaItem) {
    if (item.isPlayable) navigate(PlayerRoute(item.sourceId.value, item.id.value))
    else navigate(BrowseRoute(item.sourceId.value, item.id.value))
}
